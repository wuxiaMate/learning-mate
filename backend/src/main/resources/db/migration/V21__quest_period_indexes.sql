CREATE INDEX ix_focus_sessions_user_end ON focus_sessions (user_id, status, ended_at);
CREATE INDEX ix_room_participations_user_join ON room_participations (user_id, joined_at);
