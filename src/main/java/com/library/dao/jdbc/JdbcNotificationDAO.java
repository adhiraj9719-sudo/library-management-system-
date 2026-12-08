package com.library.dao.jdbc;

import com.library.dao.NotificationDAO;
import com.library.exception.LibraryException;
import com.library.model.Notification;
import java.time.LocalDateTime;
import java.util.List;

public class JdbcNotificationDAO implements NotificationDAO {

    private final Database db;

    public JdbcNotificationDAO(Database db) {
        this.db = db;
    }

    @Override
    public void add(int memberId, String message) throws LibraryException {
        db.insert("INSERT INTO notifications (member_id, message, created_at, is_read) VALUES (?, ?, ?, FALSE)",
                memberId, message, LocalDateTime.now());
    }

    @Override
    public List<Notification> findByMember(int memberId) throws LibraryException {
        return db.query("SELECT id, member_id, message, created_at, is_read FROM notifications "
                        + "WHERE member_id = ? ORDER BY id DESC",
                rs -> new Notification(rs.getInt("id"), rs.getInt("member_id"), rs.getString("message"),
                        rs.getTimestamp("created_at").toLocalDateTime(), rs.getBoolean("is_read")),
                memberId);
    }

    @Override
    public int countUnread(int memberId) throws LibraryException {
        return db.query("SELECT COUNT(*) FROM notifications WHERE member_id = ? AND is_read = FALSE",
                rs -> rs.getInt(1), memberId).get(0);
    }

    @Override
    public void markAllRead(int memberId) throws LibraryException {
        db.update("UPDATE notifications SET is_read = TRUE WHERE member_id = ?", memberId);
    }

    @Override
    public boolean exists(int memberId, String message) throws LibraryException {
        return !db.query("SELECT id FROM notifications WHERE member_id = ? AND message = ?",
                rs -> rs.getInt(1), memberId, message).isEmpty();
    }
}
