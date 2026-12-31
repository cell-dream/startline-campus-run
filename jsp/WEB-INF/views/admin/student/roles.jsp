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
        <h2 class="page-title">角色管理</h2>
        <div class="page-toolbar">
          <button type="button" class="el-button el-button--primary" id="btn-create">新增账号</button>
        </div>
      </div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="filter-bar">
            <div class="el-input"><input class="el-input__inner" id="q-keyword" placeholder="姓名 / 学号 / 账号 / 手机号" /></div>
            <select class="el-select" id="q-role">
              <option value="">全部角色</option>
              <option value="0">学生</option>
              <option value="1">管理员</option>
              <option value="2">裁判/录入员</option>
            </select>
            <select class="el-select" id="q-college"><option value="">学院</option></select>
            <select class="el-select" id="q-major"><option value="">专业</option></select>
            <button type="button" class="el-button el-button--primary" id="btn-search">查询</button>
            <button type="button" class="el-button" id="btn-reset">重置</button>
          </div>
          <div class="el-table el-table--striped" id="role-table"></div>
          <div class="pager-wrap" id="role-pager"></div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261231b"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/admin-roles.js?v=20261229a"></script>
</body>
</html>
