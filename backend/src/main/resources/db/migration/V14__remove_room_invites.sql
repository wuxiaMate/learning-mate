-- Existing participations keep their room, member, times and leave reason.
ALTER TABLE room_participations
    DROP FOREIGN KEY fk_room_participations_invite,
    DROP COLUMN invite_id;

DROP TABLE room_invites;
