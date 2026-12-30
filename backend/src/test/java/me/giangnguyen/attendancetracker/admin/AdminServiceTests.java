package me.giangnguyen.attendancetracker.admin;

import me.giangnguyen.attendancetracker.attendance.AttendanceService;
import me.giangnguyen.attendancetracker.attendance.type.MonthAttendanceCount;
import me.giangnguyen.attendancetracker.audit.AuditService;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import me.giangnguyen.attendancetracker.admin.dto.MonthlyStorageUsageResponse;
import me.giangnguyen.attendancetracker.admin.dto.MonthlyStorageUsageResponse.Usage;
import me.giangnguyen.attendancetracker.request.RequestService;
import me.giangnguyen.attendancetracker.request.type.MonthRequestCount;
import me.giangnguyen.attendancetracker.user.User;
import me.giangnguyen.attendancetracker.user.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import software.amazon.awssdk.core.exception.SdkClientException;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminServiceTests {
    @Mock AttendanceService attendanceService;
    @Mock RequestService requestService;
    @Mock UserService userService;
    @Mock AuditService auditService;
    @Mock ImageStorageUtil imageStorageUtil;
    @Mock StoredFileDeletionRepository storedFileDeletionRepository;
    @InjectMocks AdminService adminService;

    private StoredFileDeletion file(String key) {
        StoredFileDeletion file = new StoredFileDeletion();
        file.setId(UUID.randomUUID());
        file.setObjectKey(key);
        return file;
    }

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void groupsStoredFilesByTheMonthOfTheirRow() {
        YearMonth october = YearMonth.of(2026, 10);
        YearMonth november = YearMonth.of(2026, 11);
        when(attendanceService.getMonthsByPhotoKey()).thenReturn(
                Map.of("attendance/a", november, "attendance/b", november, "attendance/missing", october));
        when(requestService.getMonthsByAttachmentKey()).thenReturn(Map.of("requests/c", october));
        when(imageStorageUtil.getStoredFileSizes()).thenReturn(
                Map.of("attendance/a", 10L, "attendance/b", 20L, "requests/c", 5L, "attendance/orphan", 7L));

        assertEquals(new MonthlyStorageUsageResponse(List.of(
                new MonthlyStorageUsageResponse.Month(november, new Usage(2, 30), Usage.EMPTY),
                new MonthlyStorageUsageResponse.Month(october, Usage.EMPTY, new Usage(1, 5))), new Usage(1, 7)),
                adminService.getMonthlyStorageUsage());
    }

    @Test
    void keepsTheKeyOfAFailedFileAndContinues() {
        StoredFileDeletion failing = file("attendance/a");
        StoredFileDeletion working = file("attendance/b");
        when(storedFileDeletionRepository.findAll()).thenReturn(List.of(failing, working));
        doThrow(SdkClientException.create("offline")).when(imageStorageUtil).deleteImage("attendance/a");

        adminService.deleteWaitingFiles();

        verify(storedFileDeletionRepository).saveError(failing.getId(), "offline");
        verify(storedFileDeletionRepository).deleteFinished(working.getId());
        verify(storedFileDeletionRepository, never()).deleteFinished(failing.getId());
    }

    @Test
    void deletesFilesOnlyAfterTheCommit() {
        YearMonth month = YearMonth.of(2001, 2);
        UUID adminId = UUID.randomUUID();
        when(userService.getActiveUser(adminId)).thenReturn(new User());
        when(attendanceService.countAttendanceByMonth(month)).thenReturn(new MonthAttendanceCount(1, 1, 1, 1));
        when(requestService.countRequestsByMonth(month)).thenReturn(new MonthRequestCount(0, 0, 0, 0));
        when(attendanceService.deleteAttendanceByMonth(month)).thenReturn(List.of("attendance/a"));
        when(storedFileDeletionRepository.findAll()).thenReturn(List.of(file("attendance/a")));
        TransactionSynchronizationManager.initSynchronization();

        adminService.deleteMonthData(adminId, month, "02/2001");
        verify(imageStorageUtil, never()).deleteImage(any());

        TransactionSynchronizationManager.getSynchronizations().forEach(callback -> callback.afterCommit());
        verify(imageStorageUtil, timeout(5000)).deleteImage("attendance/a");
    }
}
