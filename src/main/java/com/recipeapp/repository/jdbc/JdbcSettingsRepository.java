package com.recipeapp.repository.jdbc;

import com.recipeapp.exception.DatabaseException;
import com.recipeapp.model.AppSetting;
import com.recipeapp.repository.SettingsRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class JdbcSettingsRepository extends JdbcRepository implements SettingsRepository {
    private static final String SELECT = "SELECT id, setting_key, value, description, updated_at, updated_by FROM settings";

    public JdbcSettingsRepository(DataSource dataSource) {
        super(dataSource);
    }

    @Override
    public Optional<AppSetting> findByKey(String key) {
        return find(SELECT + " WHERE setting_key = ?", JdbcSettingsRepository::map, key);
    }

    @Override
    public Optional<AppSetting> findById(String id) {
        return find(SELECT + " WHERE id = ?", JdbcSettingsRepository::map, id);
    }

    @Override
    public List<AppSetting> findAll() {
        return list(SELECT + " ORDER BY id", JdbcSettingsRepository::map);
    }

    static void insert(Connection connection, AppSetting setting, Instant updated) throws SQLException {
        execute(connection, """
                INSERT INTO settings (id, setting_key, value, description, updated_at, updated_by)
                VALUES (?, ?, ?, ?, ?, ?)
                """, setting.getId(), setting.getKey(), setting.getValue(), setting.getDescription(),
                updated, setting.getUpdatedBy());
    }

    @Override
    public AppSetting create(AppSetting setting) {
        validate("create setting", setting::validate);
        Instant updated = timestamp(setting.getUpdatedAt(), Instant.now());
        connect("create setting", connection -> {
            insert(connection, setting, updated);
            return null;
        });
        setting.setUpdatedAt(updated);
        return setting;
    }

    @Override
    public AppSetting update(AppSetting setting) {
        validate("update setting", setting::validate);
        Instant updated = timestamp(null, Instant.now());
        transaction("update setting", connection -> {
            one(connection, "SELECT 1 FROM settings WHERE id = ? FOR UPDATE", row -> row.getInt(1), setting.getId())
                    .orElseThrow(() -> new DatabaseException("Setting not found: " + setting.getId()));
            execute(connection, """
                    UPDATE settings SET setting_key = ?, value = ?, description = ?, updated_at = ?, updated_by = ?
                    WHERE id = ?
                    """, setting.getKey(), setting.getValue(), setting.getDescription(), updated,
                    setting.getUpdatedBy(), setting.getId());
            return null;
        });
        setting.setUpdatedAt(updated);
        return setting;
    }

    @Override
    public void delete(String id) {
        delete("DELETE FROM settings WHERE id = ?", id);
    }

    @Override
    public boolean existsByKey(String key) {
        return find("SELECT 1 FROM settings WHERE setting_key = ?", row -> row.getInt(1), key).isPresent();
    }

    @Override
    public long count() {
        return queryCount("SELECT count(*) FROM settings");
    }

    private static AppSetting map(ResultSet row) throws SQLException {
        return new AppSetting(row.getString("id"), row.getString("setting_key"), row.getString("value"),
                row.getString("description"), instant(row, "updated_at"), row.getString("updated_by"));
    }
}
