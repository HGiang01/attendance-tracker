package me.giangnguyen.attendancetracker.form.type;

public enum LimitUnit {
    MINUTE, HOUR, DAY, COUNT;

    public boolean supports(FormType type) {
        return switch (type) {
            case LEAVE, FIELD -> this != MINUTE;
            case LATE_EARLY, OVERTIME -> this == MINUTE || this == HOUR || this == COUNT;
            case ATTENDANCE_ADJUSTMENT -> this == COUNT;
            case BUSINESS_TRIP -> this == DAY || this == COUNT;
        };
    }
}
