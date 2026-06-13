USE job_scheduler;

INSERT INTO employees (name, email, role_title, max_hours_per_week, active) VALUES
('Alice Chen', 'alice@example.com', 'Cashier', 40, 1),
('Bob Martinez', 'bob@example.com', 'Kitchen', 40, 1),
('Carol Singh', 'carol@example.com', 'Manager', 45, 1),
('Dan Kim', 'dan@example.com', 'Cashier', 32, 1);

INSERT INTO shift_templates (name, start_time, end_time, role_required, color) VALUES
('Morning', '06:00:00', '14:00:00', 'Staff', '#22c55e'),
('Afternoon', '14:00:00', '22:00:00', 'Staff', '#3b82f6'),
('Evening', '18:00:00', '23:00:00', 'Staff', '#a855f7');
