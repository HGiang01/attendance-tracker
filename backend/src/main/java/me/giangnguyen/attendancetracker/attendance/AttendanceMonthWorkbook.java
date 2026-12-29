package me.giangnguyen.attendancetracker.attendance;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.DayOfWeek;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

import org.apache.poi.ss.usermodel.CellCopyPolicy;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;

import me.giangnguyen.attendancetracker.attendance.type.AttendanceMonthRow;

/** Fills the accountant's timesheet template. The total columns stay empty for the accountant's formulas. */
final class AttendanceMonthWorkbook {
    private static final Locale VIETNAMESE = Locale.of("vi", "VN");
    private static final int PERIOD_ROW = 4;
    private static final int DATE_ROW = 6;
    private static final int WEEKDAY_ROW = 7;
    private static final int FIRST_EMPLOYEE_ROW = 9;
    private static final int SIGNING_DATE_ROW = 14;
    private static final int FIRST_DAY_COLUMN = 4;
    // The template is laid out for a month that has its first Sunday on day 6.
    private static final int SUNDAY_COLUMN = 9;
    private static final int MAX_DAYS = 31;

    private AttendanceMonthWorkbook() {}

    static byte[] write(YearMonth month, List<AttendanceMonthRow> rows) {
        try (var template = new ClassPathResource("templates/attendance-month.xlsx").getInputStream();
             var workbook = new XSSFWorkbook(template);
             var output = new ByteArrayOutputStream()) {
            var sheet = workbook.getSheetAt(0);
            sheet.getRow(PERIOD_ROW).getCell(21).setCellValue(month.getMonthValue());
            sheet.getRow(PERIOD_ROW).getCell(24).setCellValue(month.getYear());
            sheet.getRow(SIGNING_DATE_ROW).getCell(30).setCellValue(month.atEndOfMonth());
            fillDayColumns(sheet, month);
            fillEmployees(sheet, rows);

            workbook.write(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void fillDayColumns(XSSFSheet sheet, YearMonth month) {
        for (int rowIndex = DATE_ROW; rowIndex <= FIRST_EMPLOYEE_ROW; rowIndex++) {
            var row = sheet.getRow(rowIndex);
            var weekdayStyle = row.getCell(FIRST_DAY_COLUMN).getCellStyle();
            var sundayStyle = row.getCell(SUNDAY_COLUMN).getCellStyle();
            for (int day = 1; day <= month.lengthOfMonth(); day++) {
                boolean sunday = month.atDay(day).getDayOfWeek() == DayOfWeek.SUNDAY;
                row.getCell(FIRST_DAY_COLUMN + day - 1).setCellStyle(sunday ? sundayStyle : weekdayStyle);
            }
        }

        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            var date = month.atDay(day);
            int column = FIRST_DAY_COLUMN + day - 1;
            sheet.getRow(DATE_ROW).getCell(column).setCellValue(date);
            sheet.getRow(WEEKDAY_ROW).getCell(column)
                    .setCellValue(date.getDayOfWeek().getDisplayName(TextStyle.FULL, VIETNAMESE));
        }
        for (int day = month.lengthOfMonth() + 1; day <= MAX_DAYS; day++) {
            sheet.setColumnHidden(FIRST_DAY_COLUMN + day - 1, true);
        }
    }

    private static void fillEmployees(XSSFSheet sheet, List<AttendanceMonthRow> rows) {
        if (rows.isEmpty()) return;

        // The template has one employee row, so make room above the legend and signatures.
        if (rows.size() > 1) {
            sheet.shiftRows(FIRST_EMPLOYEE_ROW + 1, sheet.getLastRowNum(), rows.size() - 1, true, false);
            var templateRow = sheet.getRow(FIRST_EMPLOYEE_ROW);
            for (int i = 1; i < rows.size(); i++) {
                sheet.createRow(FIRST_EMPLOYEE_ROW + i).copyRowFrom(templateRow, new CellCopyPolicy());
            }
        }

        for (int i = 0; i < rows.size(); i++) {
            var employee = rows.get(i);
            var row = sheet.getRow(FIRST_EMPLOYEE_ROW + i);
            row.getCell(0).setCellValue(i + 1);
            row.getCell(2).setCellValue(employee.fullName());
            row.getCell(3).setCellValue(employee.position());
            for (int day = 0; day < employee.marks().size(); day++) {
                row.getCell(FIRST_DAY_COLUMN + day).setCellValue(employee.marks().get(day));
            }
        }
    }
}
