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
        <h2 class="page-title">补测资格审核</h2>
        <span class="page-sub">不合格名单由体测评分自动生成，审核后可安排补测</span>
      </div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="filter-bar">
            <div class="el-input"><input class="el-input__inner" id="q-term" placeholder="学期，如 2026-2027-1" /></div>
            <select class="el-select" id="q-status"><option value="">审核状态</option></select>
            <button type="button" class="el-button el-button--primary" id="btn-search">查询</button>
            <button type="button" class="el-button" id="btn-reset">重置</button>
          </div>
          <div class="el-table el-table--striped" id="eligibility-table"></div>
          <div class="pager-wrap" id="eligibility-pager"></div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228j"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228j"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/admin-fitness-eligibility.js?v=20261228j"></script>
</body>
</html>
