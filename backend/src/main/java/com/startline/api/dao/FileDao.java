package com.startline.api.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** 上传文件元数据 DAO。 */
public interface FileDao {

    long insert(Connection conn, String category, long ownerId, String originalName,
                String storedName, String relativePath, String contentType, long fileSize,
                String bizType, Long bizId) throws SQLException;

    Map<String, Object> findById(long id) throws SQLException;

    Map<String, Object> findById(Connection conn, long id) throws SQLException;

    List<Map<String, Object>> list(long viewerId, int viewerRole, String category, int page, int size)
            throws SQLException;

    long count(long viewerId, int viewerRole, String category) throws SQLException;

    int delete(Connection conn, long id) throws SQLException;
}
