<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body data-intro="1">
  <%@ include file="/WEB-INF/views/common/header.jspf" %>
  <main class="app-main">
    <section class="page" id="files-page">
      <div class="page-header">
        <h2 class="page-title">文件中心</h2>
        <span class="page-sub">上传 → 预览 → 受控下载 → 删除</span>
      </div>
      <div class="el-row" style="gap:16px 0">
        <div class="el-col el-col--md-8">
          <div class="el-card">
            <div class="el-card__header">上传文件</div>
            <div class="el-card__body">
              <form id="upload-form" class="el-form" autocomplete="off">
                <div class="el-form-item">
                  <label class="el-form-item__label" style="width:72px">分类</label>
                  <div class="el-form-item__content">
                    <div class="el-input"><select class="el-select" id="upload-category">
                      <option value="attachment">附件（jpg/png/gif/webp/pdf，≤5MB）</option>
                      <option value="cover">封面（jpg/jpeg/png，≤2MB）</option>
                      <option value="avatar">头像（jpg/jpeg/png，≤2MB）</option>
                    </select></div>
                  </div>
                </div>
                <div class="el-form-item">
                  <label class="el-form-item__label" style="width:72px">文件</label>
                  <div class="el-form-item__content">
                    <label class="el-upload"><input type="file" id="upload-file" accept=".jpg,.jpeg,.png,.gif,.webp,.pdf" />
                      <span class="el-button el-button--primary is-plain">选择文件</span>
                    </label>
                    <span class="upload-file__name" id="upload-file-name" hidden></span>
                  </div>
                </div>
                <div class="el-alert el-alert--info"><span>服务端校验类型与大小、UUID 重命名防覆盖，数据库仅保存相对路径；图片可直接预览，下载需登录且仅上传人或管理员可访问。</span></div>
                <div class="form-actions">
                  <button type="button" class="el-button el-button--primary" id="btn-upload">上传文件</button>
                </div>
              </form>
            </div>
          </div>
        </div>
        <div class="el-col el-col--md-16">
          <div class="el-card">
            <div class="el-card__header" id="files-head">我的文件</div>
            <div class="el-card__body">
              <div class="filter-bar">
                <select class="el-select" id="q-category">
                  <option value="">全部分类</option>
                  <option value="attachment">附件</option>
                  <option value="cover">封面</option>
                  <option value="avatar">头像</option>
                </select>
                <button type="button" class="el-button el-button--primary" id="btn-search">查询</button>
                <button type="button" class="el-button" id="btn-reset">重置</button>
              </div>
              <div class="el-table el-table--striped" id="files-table"></div>
              <div class="pager-wrap" id="files-pager"></div>
            </div>
          </div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <%@ include file="/WEB-INF/views/common/modal.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/files.js?v=20261229a"></script>
</body>
</html>
