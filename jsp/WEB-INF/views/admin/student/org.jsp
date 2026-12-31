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
        <h2 class="page-title">学院专业管理</h2>
        <span class="page-sub">两级组织架构：学院 → 专业；无业务引用可删除，已产生业务数据时仅可停用</span>
      </div>
      <div class="el-row" style="gap:16px 0">
        <div class="el-col el-col--lg-11">
          <div class="el-card">
            <div class="el-card__header" style="display:flex;justify-content:space-between;align-items:center">
              <span>学院</span>
              <button type="button" class="el-button el-button--primary el-button--small" id="btn-college-create">新增学院</button>
            </div>
            <div class="el-card__body"><div class="el-table el-table--striped" id="college-table"></div></div>
          </div>
        </div>
        <div class="el-col el-col--lg-13">
          <div class="el-card">
            <div class="el-card__header" style="display:flex;justify-content:space-between;align-items:center">
              <span>专业</span>
              <div class="page-toolbar">
                <select class="el-select el-input--small" id="major-college-filter" style="width:140px"><option value="">全部学院</option></select>
                <button type="button" class="el-button el-button--primary el-button--small" id="btn-major-create">新增专业</button>
              </div>
            </div>
            <div class="el-card__body"><div class="el-table el-table--striped" id="major-table"></div></div>
          </div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261231b"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/admin-org.js?v=20261231a"></script>
</body>
</html>
