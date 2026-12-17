package me.giangnguyen.attendancetracker.request;

import me.giangnguyen.attendancetracker.project.Project;
import me.giangnguyen.attendancetracker.project.Shift;
import org.springframework.stereotype.Service;

@Service
public class RequestService {
    public void assignReferences(Request request, RequestType type, Project project, Shift shift) {
        request.setRequestType(type);
        request.setRequestTypeCode(type.getCode());
        request.setProject(project);
        request.setProjectWorkMode(project == null ? null : project.getWorkMode());
        request.setShift(shift);
    }
}
