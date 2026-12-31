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
        <h2 class="page-title">体测成绩录入</h2>
        <span class="page-sub">录入与评分解耦：录入仅提交原始值，得分与等级由后端按标准计算</span>
      </div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="filter-bar">
            <select class="el-select" id="project-select" style="width:200px"><option value="">选择体测项目</option></select>
            <div class="el-input" style="width:180px"><input class="el-input__inner" id="term-input" value="2026-2027-1" placeholder="学期，如 2026-2027-1" /></div>
            <button type="button" class="el-button el-button--primary" id="btn-query">查询成绩</button>
            <button type="button" class="el-button el-button--success is-plain" id="btn-import">按项目批量导入</button>
          </div>
          <form id="single-form" class="el-form el-form--inline" autocomplete="off">
            <div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">学生 ID</label><div class="el-form-item__content"><div class="el-input-number" data-step="1"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="studentId" min="1" /><button type="button" class="el-input-number__increase">+</button></div></div></div>
            <div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">原始成绩</label><div class="el-form-item__content"><div class="el-input-number" data-step="1" data-precision="2"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="rawValue" step="1" /><button type="button" class="el-input-number__increase">+</button></div></div></div>
            <div class="el-form-item"><div class="el-form-item__content"><button type="button" class="el-button el-button--primary" id="btn-submit-single">录入单条成绩</button></div></div>
          </form>
          <div id="single-result"></div>
          <p class="muted">提示：学生 ID 对应学生账号的 userId（管理员可在「角色管理」中查看）；批量导入按当前所选项目与学期处理。</p>
        </div>
      </div>
      <div class="el-card">
        <div class="el-card__header">成绩列表</div>
        <div class="el-card__body">
          <div class="filter-bar">
            <div class="el-input"><input class="el-input__inner" id="q-keyword" placeholder="学号 / 姓名" /></div>
            <button type="button" class="el-button el-button--primary" id="btn-search">查询</button>
            <button type="button" class="el-button" id="btn-reset">重置</button>
          </div>
          <div class="el-table el-table--striped" id="fitness-record-table"></div>
          <div class="pager-wrap" id="fitness-record-pager"></div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261231a"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/referee-fitness-input.js?v=20261229a"></script>
</body>
</html>
