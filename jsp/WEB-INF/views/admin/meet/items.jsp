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
        <h2 class="page-title">运动会项目管理</h2>
        <div class="page-toolbar">
          <select class="el-select" id="event-select" style="width:240px"><option value="">选择运动会</option></select>
          <button type="button" class="el-button el-button--primary" id="btn-create">新增项目</button>
        </div>
      </div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="el-table el-table--striped" id="meet-item-table"></div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228g"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228g"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/admin-meet-items.js?v=20261228g"></script>
</body>
</html>
