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
        <h2 class="page-title">体测项目管理</h2>
        <span class="page-sub">项目与评分标准分离配置，标准调整后可触发全量重算</span>
      </div>
      <div class="el-row" style="gap:16px 0">
        <div class="el-col el-col--lg-10">
          <div class="el-card">
            <div class="el-card__header" style="display:flex;justify-content:space-between;align-items:center">
              <span>体测项目</span>
              <button type="button" class="el-button el-button--primary el-button--small" id="btn-project-create">新增项目</button>
            </div>
            <div class="el-card__body"><div class="el-table el-table--striped" id="project-table"></div></div>
          </div>
        </div>
        <div class="el-col el-col--lg-14">
          <div class="el-card">
            <div class="el-card__header" style="display:flex;justify-content:space-between;align-items:center">
              <span id="standard-title">评分标准</span>
              <div class="page-toolbar">
                <button type="button" class="el-button el-button--warning el-button--small is-plain" id="btn-recalc">重算成绩</button>
                <button type="button" class="el-button el-button--primary el-button--small" id="btn-standard-create">新增标准</button>
              </div>
            </div>
            <div class="el-card__body"><div class="el-table el-table--striped" id="standard-table"></div></div>
          </div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261231a"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/admin-fitness-projects.js?v=20261229a"></script>
</body>
</html>
