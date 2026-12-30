package me.giangnguyen.attendancetracker.admin.dto;

import java.time.YearMonth;
import java.util.List;

public record MonthlyStorageUsageResponse(List<Month> months, Usage unknown) {
    public record Month(YearMonth month, Usage attendance, Usage requests) {}

    public record Usage(long files, long bytes) {
        public static final Usage EMPTY = new Usage(0, 0);

        public Usage plus(long fileBytes) {
            return new Usage(files + 1, bytes + fileBytes);
        }
    }
}
