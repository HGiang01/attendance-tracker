package me.giangnguyen.attendancetracker.request;

import me.giangnguyen.attendancetracker.form.Form;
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
    private final RequestRepository requestRepository;

    public Optional<Request> findApprovedRequestForDate(UUID userId, LocalDate date) {
        return requestRepository.findApprovedRequestForDate(userId, date);
    }

    public void assignReferences(Request request, Form type, Project project, Shift shift) {
        request.setForm(type);
        request.setProject(project);
        request.setShift(shift);
    }
}
