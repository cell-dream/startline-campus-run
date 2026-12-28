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
        <h2 class="page-title">异常记录检测</h2>
        <span class="page-sub">异常由后端按配速 / 打卡顺序 / 里程 / 时间窗四类规则自动检测</span>
      </div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="filter-bar">
            <select class="el-select" id="q-type"><option value="">异常类型</option></select>
            <select class="el-select" id="q-status"><option value="">处理状态</option></select>
            <button type="button" class="el-button el-button--primary" id="btn-search">查询</button>
            <button type="button" class="el-button" id="btn-reset">重置</button>
          </div>
          <div class="el-table el-table--striped" id="anomaly-table"></div>
          <div class="pager-wrap" id="anomaly-pager"></div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228i"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228i"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/admin-run-anomalies.js?v=20261228i"></script>
</body>
</html>
