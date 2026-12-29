package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.service.FileService;
import com.startline.api.service.impl.FileServiceImpl;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * 头像等已上传文件的受控访问（Servlet Part API 上传入口为 POST /auth/avatar）：
 * - GET    /files/{id}：文件元数据；
 * - GET    /files/{id}/preview：图片在线预览（inline，仅上传人/管理员）；
 * - GET    /files/{id}/download：受控下载（attachment，仅上传人/管理员）；
 * - DELETE /files/{id}：删除记录并同步删除磁盘文件。
 */
@WebServlet(urlPatterns = {"/files/*"})
public class FileServlet extends BaseApiServlet {

    private final FileService fileService = new FileServiceImpl();

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        Long id = idOf(path);
        if (id == null) {
            throw ApiException.notFound("接口不存在");
        }
        if (path.endsWith("/preview")) {
            requireMethod(method, "GET");
            Map<String, Object> file = fileService.findForAccess(id, uid(req), role(req));
            if (!Boolean.TRUE.equals(file.get("isImage"))) {
                throw ApiException.fileInvalid("该文件类型不支持在线预览，请下载后查看");
            }
            stream(resp, file, false);
        } else if (path.endsWith("/download")) {
            requireMethod(method, "GET");
            stream(resp, fileService.findForAccess(id, uid(req), role(req)), true);
        } else if (("/files/" + id).equals(path)) {
            if ("GET".equals(method)) {
                ok(resp, fileService.findForAccess(id, uid(req), role(req)));
            } else if ("DELETE".equals(method)) {
                fileService.delete(id, uid(req), role(req));
                ok(resp, null);
            } else {
                throw ApiException.badRequest("不支持的请求方法");
            }
        } else {
            throw ApiException.notFound("接口不存在");
        }
    }

    private void stream(HttpServletResponse resp, Map<String, Object> file, boolean attachment)
            throws IOException {
        Path path = FileServiceImpl.diskPath(file);
        if (!Files.isRegularFile(path)) {
            throw ApiException.notFound("磁盘文件不存在或已被清理");
        }
        String name = String.valueOf(file.get("originalName") == null ? "download" : file.get("originalName"));
        String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
        Object contentType = file.get("contentType");
        resp.setContentType(contentType == null || String.valueOf(contentType).isBlank()
                ? "application/octet-stream" : String.valueOf(contentType));
        resp.setHeader("Content-Disposition",
                (attachment ? "attachment" : "inline") + "; filename*=UTF-8''" + encoded);
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("Cache-Control", "private, max-age=60");
        resp.setContentLengthLong(Files.size(path));
        Files.copy(path, resp.getOutputStream());
        resp.flushBuffer();
    }

    private void requireMethod(String actual, String expected) {
        if (!expected.equals(actual)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private Long idOf(String path) {
        String[] parts = path.split("/");
        if (parts.length < 3 || !"files".equals(parts[1])) {
            return null;
        }
        try {
            return Long.parseLong(parts[2]);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
