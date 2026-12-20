package me.giangnguyen.attendancetracker.request;

import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.Shift;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RequestService {
    private final RequestRepository requests;

    public Optional<Request> findApprovedRequestForDate(UUID userId, LocalDate date) {
        return requests.findApprovedRequestForDate(userId, date);
    }

    public void assignReferences(Request request, RequestType type, Project project, Shift shift) {
        request.setRequestType(type);
        request.setRequestTypeCode(type.getCode());
        request.setProject(project);
        request.setShift(shift);
    }
}
