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
        <h2 class="page-title">报名审核</h2>
        <button type="button" class="el-button el-button--warning is-plain" id="btn-recheck" disabled>批量资格复核</button>
      </div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="filter-bar">
            <select class="el-select" id="q-event" style="width:220px"><option value="">选择赛事</option></select>
            <select class="el-select" id="q-status"><option value="">报名状态</option></select>
            <div class="el-input"><input class="el-input__inner" id="q-keyword" placeholder="姓名 / 学号 / 参赛号" /></div>
            <button type="button" class="el-button el-button--primary" id="btn-search">查询</button>
            <button type="button" class="el-button" id="btn-reset">重置</button>
          </div>
          <div class="el-table el-table--striped" id="reg-table"></div>
          <div class="pager-wrap" id="reg-pager"></div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261231a"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/admin-registrations.js?v=20261231a"></script>
</body>
</html>
