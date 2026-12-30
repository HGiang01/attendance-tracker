package me.giangnguyen.attendancetracker.admin.dto;

import java.util.List;

/** Files still waiting to be deleted from storage. Only failed ones are listed. */
public record UndeletedFilesResponse(long remaining, List<FailedFile> failed) {
    public record FailedFile(String objectKey, String error) {}
}
