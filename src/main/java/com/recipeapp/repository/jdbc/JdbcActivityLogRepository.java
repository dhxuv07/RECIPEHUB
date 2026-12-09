package com.recipeapp.repository.jdbc;

import com.recipeapp.exception.DatabaseException;
import com.recipeapp.model.ActivityLog;
import com.recipeapp.model.ActivityType;
import com.recipeapp.repository.ActivityLogRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class JdbcActivityLogRepository extends JdbcRepository implements ActivityLogRepository {
    private static final String SELECT = "SELECT id, user_id, action, details, occurred_at FROM activity_logs";
    private static final String RECENT_FIRST = " ORDER BY occurred_at DESC, id";

    public JdbcActivityLogRepository(DataSource dataSource) {
        super(dataSource);
    }

    static void insert(Connection connection, ActivityLog log, Instant occurred) throws SQLException {
        execute(connection, """
                INSERT INTO activity_logs (id, user_id, action, details, occurred_at)
                VALUES (?, ?, ?, ?, ?)
                """, log.getId(), log.getUserId(), log.getAction().getValue(), log.getDetails(), occurred);
    }

    @Override
    public ActivityLog create(ActivityLog log) {
        validate("create activity log", log::validate);
        Instant occurred = timestamp(log.getTimestamp(), Instant.now());
        connect("create activity log", connection -> {
            insert(connection, log, occurred);
            return null;
        });
        log.setTimestamp(occurred);
        return log;
    }

    @Override
    public Optional<ActivityLog> findById(String id) {
        return find(SELECT + " WHERE id = ?", JdbcActivityLogRepository::map, id);
    }

    @Override
    public List<ActivityLog> findRecent(int limit) {
        if (limit < 0) {
            throw new DatabaseException("Activity log limit cannot be negative");
        }
        return list(SELECT + RECENT_FIRST + " LIMIT ?", JdbcActivityLogRepository::map, limit);
    }

    @Override
    public List<ActivityLog> findByUserId(String userId) {
        return list(SELECT + " WHERE user_id = ?" + RECENT_FIRST, JdbcActivityLogRepository::map, userId);
    }

    @Override
    public List<ActivityLog> findByActionType(ActivityType action) {
        return list(SELECT + " WHERE action = ?" + RECENT_FIRST, JdbcActivityLogRepository::map, action.getValue());
    }

    @Override
    public long count() {
        return queryCount("SELECT count(*) FROM activity_logs");
    }

    private static ActivityLog map(ResultSet row) throws SQLException {
        return new ActivityLog(row.getString("id"), row.getString("user_id"),
                ActivityType.fromValue(row.getString("action")), row.getString("details"), instant(row, "occurred_at"));
    }
}
