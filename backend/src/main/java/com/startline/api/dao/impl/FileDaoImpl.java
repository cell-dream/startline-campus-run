package com.startline.api.dao.impl;

import com.startline.api.dao.FileDao;
import com.startline.api.util.DBUtil;
import com.startline.api.util.FileStorage;
import com.startline.api.util.Sql;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** 上传文件元数据 DAO 实现：数据库只保存相对路径、原文件名与元数据。 */
public class FileDaoImpl implements FileDao {

    private static final String SELECT =
            "SELECT f.id, f.category, f.owner_id AS ownerId, u.real_name AS ownerName, "
                    + "f.original_name AS originalName, f.stored_name AS storedName, "
                    + "f.relative_path AS relativePath, f.content_type AS contentType, "
                    + "f.file_size AS fileSize, f.biz_type AS bizType, f.biz_id AS bizId, "
                    + "f.status, f.upload_time AS uploadTime FROM t_file f "
                    + "LEFT JOIN t_user u ON u.id = f.owner_id ";

    @Override
    public long insert(Connection conn, String category, long ownerId, String originalName,
                       String storedName, String relativePath, String contentType, long fileSize,
                       String bizType, Long bizId) throws SQLException {
        return Sql.insert(conn,
                "INSERT INTO t_file (category, owner_id, original_name, stored_name, relative_path, "
                        + "content_type, file_size, biz_type, biz_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                category, ownerId, originalName, storedName, relativePath, contentType, fileSize,
                bizType, bizId);
    }

    @Override
    public Map<String, Object> findById(long id) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            return findById(conn, id);
        }
    }

    @Override
    public Map<String, Object> findById(Connection conn, long id) throws SQLException {
        Map<String, Object> row = Sql.one(conn, SELECT + "WHERE f.id = ? AND f.status = 1", id);
        return decorate(row);
    }

    @Override
    public List<Map<String, Object>> list(long viewerId, int viewerRole, String category,
                                          int page, int size) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE f.status = 1 ");
        if (viewerRole != 1) {
            sql.append("AND f.owner_id = ? ");
        }
        if (category != null && !category.isBlank()) {
            sql.append("AND f.category = ? ");
        }
        sql.append("ORDER BY f.upload_time DESC, f.id DESC LIMIT ? OFFSET ?");
        try (Connection conn = DBUtil.getConnection()) {
            java.util.List<Object> args = new java.util.ArrayList<>();
            if (viewerRole != 1) {
                args.add(viewerId);
            }
            if (category != null && !category.isBlank()) {
                args.add(category.trim());
            }
            args.add(size);
            args.add(Math.max(page - 1, 0) * size);
            List<Map<String, Object>> rows = Sql.query(conn, sql.toString(), args.toArray());
            rows.forEach(this::decorate);
            return rows;
        }
    }

    @Override
    public long count(long viewerId, int viewerRole, String category) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM t_file WHERE status = 1 ");
        if (viewerRole != 1) {
            sql.append("AND owner_id = ? ");
        }
        if (category != null && !category.isBlank()) {
            sql.append("AND category = ? ");
        }
        try (Connection conn = DBUtil.getConnection()) {
            java.util.List<Object> args = new java.util.ArrayList<>();
            if (viewerRole != 1) {
                args.add(viewerId);
            }
            if (category != null && !category.isBlank()) {
                args.add(category.trim());
            }
            return Sql.count(conn, sql.toString(), args.toArray());
        }
    }

    @Override
    public int delete(Connection conn, long id) throws SQLException {
        return Sql.update(conn, "DELETE FROM t_file WHERE id = ?", id);
    }

    private Map<String, Object> decorate(Map<String, Object> row) {
        if (row == null) {
            return null;
        }
        long id = ((Number) row.get("id")).longValue();
        String name = String.valueOf(row.get("originalName") == null ? "" : row.get("originalName"));
        String ext = FileStorage.extensionOf(name);
        row.put("extension", ext);
        row.put("isImage", FileStorage.isImage(ext));
        row.put("fileSizeLabel", FileStorage.formatSize(
                row.get("fileSize") instanceof Number n ? n.longValue() : 0L));
        row.put("previewUrl", "/files/" + id + "/preview");
        row.put("downloadUrl", "/files/" + id + "/download");
        return row;
    }
}
