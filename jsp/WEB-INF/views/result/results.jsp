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
      <div class="page-header"><h2 class="page-title">成绩查询</h2></div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="el-tabs">
            <div class="el-tabs__header">
              <div class="el-tabs__nav">
                <button type="button" class="el-tabs__item is-active" data-tab="my">我的成绩</button>
                <button type="button" class="el-tabs__item" data-tab="board">赛事成绩榜</button>
              </div>
            </div>
            <div data-pane="my">
              <div class="el-table el-table--striped" id="my-result-table"></div>
            </div>
            <div data-pane="board" hidden>
              <div class="filter-bar">
                <select class="el-select" id="board-event" style="width:260px"></select>
                <button type="button" class="el-button" id="btn-board-refresh">刷新</button>
                <button type="button" class="el-button el-button--primary is-plain" id="btn-export" hidden>导出成绩榜</button>
              </div>
              <div class="el-table el-table--striped" id="board-table"></div>
            </div>
          </div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261231a"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/results.js?v=20261229a"></script>
</body>
</html>
