package com.startline.api.service;

import jakarta.servlet.http.Part;

import java.util.Map;

/** 上传文件业务服务：校验、落盘、元数据、权限、预览、下载与删除清理。 */
public interface FileService {

    Map<String, Object> upload(Part part, String category, long uid,
                               String bizType, Long bizId, boolean asAvatar);

    Map<String, Object> list(long viewerId, int viewerRole, String category, int page, int size);

    Map<String, Object> findForAccess(long id, long uid, int role);

    void delete(long id, long uid, int role);
}
