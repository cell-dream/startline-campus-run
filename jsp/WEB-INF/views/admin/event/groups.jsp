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
        <div>
          <h2 class="page-title">组别管理</h2>
          <p class="page-sub" id="event-sub">赛事</p>
        </div>
        <div class="page-toolbar">
          <button type="button" class="el-button" id="btn-back">返回赛事管理</button>
          <button type="button" class="el-button el-button--primary" id="btn-create">新增组别</button>
        </div>
      </div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="el-table el-table--striped" id="group-table"></div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228j"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228j"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/admin-groups.js?v=20261228j"></script>
</body>
</html>
