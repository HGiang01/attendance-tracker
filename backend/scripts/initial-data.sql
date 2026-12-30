-- Creates the first position, office project, shift and admin in an empty database.
-- Run it once with psql after the backend has applied the migrations. See docs/setup.md.
\set ON_ERROR_STOP on
\encoding UTF8

BEGIN;

DO
$$
BEGIN
    IF EXISTS (SELECT FROM users) THEN
        RAISE EXCEPTION 'Database đã có tài khoản, không thay đổi gì.';
    END IF;
END;
$$;

\prompt 'Email của admin: ' email
\prompt 'Họ và tên: ' full_name
\prompt 'Số CCCD (12 chữ số): ' citizen_id
\prompt 'Tên chức vụ cấp 2 (ví dụ Giám đốc): ' position_name
\prompt 'Tên dự án văn phòng (ví dụ Văn phòng chính): ' project_name
\prompt 'Địa chỉ văn phòng: ' location
\prompt 'Tên ca (ví dụ Ca hành chính): ' shift_name
\prompt 'Giờ vào ca (ví dụ 08:00): ' start_time
\prompt 'Giờ tan ca (ví dụ 17:00): ' end_time
\prompt 'Giờ bắt đầu nghỉ trưa (Enter nếu không có): ' break_start_time
\prompt 'Giờ hết nghỉ trưa (Enter nếu không có): ' break_end_time
\prompt 'Ngày làm việc, thứ Hai là 1, Chủ nhật là 7 (ví dụ 1,2,3,4,5): ' working_days

INSERT INTO positions (name, level)
VALUES (btrim(:'position_name'), 2)
RETURNING id AS position_id \gset

INSERT INTO projects (name, location, start_date)
VALUES (btrim(:'project_name'), btrim(:'location'), (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date)
RETURNING id AS project_id \gset

INSERT INTO shifts (project_id, name, start_time, end_time, break_start_time, break_end_time, working_days)
VALUES (:'project_id', btrim(:'shift_name'), :'start_time', :'end_time',
        nullif(btrim(:'break_start_time'), '')::time, nullif(btrim(:'break_end_time'), '')::time,
        string_to_array(:'working_days', ',')::integer[])
RETURNING id AS shift_id \gset

-- '!' matches no password, so the admin has to set one through "Quên mật khẩu?".
INSERT INTO users (full_name, email, citizen_id, password_hash, role, position_id,
                   default_project_id, default_shift_id, default_work_mode)
VALUES (btrim(:'full_name'), lower(btrim(:'email')), btrim(:'citizen_id'), '!', 'ADMIN', :'position_id',
        :'project_id', :'shift_id', 'OFFICE');

COMMIT;

\echo 'Đã tạo xong. Mở trang đăng nhập, bấm "Quên mật khẩu?" để đặt mật khẩu cho admin.'
