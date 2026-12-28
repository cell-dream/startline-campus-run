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
        <h2 class="page-title">成绩公示与获奖公示</h2>
        <div class="page-toolbar">
          <button type="button" class="el-button el-button--primary is-plain" id="btn-print">打印当前页</button>
          <button type="button" class="el-button el-button--success" id="btn-open-print">打开打印页</button>
        </div>
      </div>
      <div class="el-card">
        <div class="el-card__body">
          <div class="filter-bar">
            <select class="el-select" id="event-select" style="width:220px"><option value="">选择运动会</option></select>
            <select class="el-select" id="item-select" style="width:180px"><option value="">全部项目</option></select>
          </div>
          <div class="el-tabs">
            <div class="el-tabs__header">
              <div class="el-tabs__nav">
                <button type="button" class="el-tabs__item is-active" data-tab="results">成绩公示</button>
                <button type="button" class="el-tabs__item" data-tab="awards">获奖公示</button>
              </div>
            </div>
            <div class="el-table el-table--striped" id="publish-table"></div>
          </div>
          <p class="muted mt-10">公示数据由后端缓存（成绩变更后失效）；打印页使用独立布局（隐藏导航、分页控制、页脚标注生成时间）。</p>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228c"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228c"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/meet-publish.js?v=20261228c"></script>
</body>
</html>
