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
    <section class="page">
      <div class="page-header">
        <h2 class="page-title">打卡点与路线管理</h2>
        <button type="button" class="el-button el-button--primary" id="btn-route-create">新增路线</button>
      </div>
      <div class="el-row" style="gap:16px 0">
        <div class="el-col el-col--lg-11">
          <div class="el-card">
            <div class="el-card__header">路线列表</div>
            <div class="el-card__body"><div class="el-table el-table--striped" id="route-table"></div></div>
          </div>
        </div>
        <div class="el-col el-col--lg-13">
          <div class="el-card">
            <div class="el-card__header" style="display:flex;justify-content:space-between;align-items:center">
              <span id="checkpoint-title">打卡点</span>
              <button type="button" class="el-button el-button--primary el-button--small" id="btn-checkpoint-create">新增打卡点</button>
            </div>
            <div class="el-card__body"><div class="el-table el-table--striped" id="checkpoint-table"></div></div>
          </div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228f"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228f"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/admin-run-routes.js?v=20261228f"></script>
</body>
</html>
