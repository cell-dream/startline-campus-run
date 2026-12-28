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
        <h2 class="page-title">赛程编排</h2>
        <div class="page-toolbar">
          <select class="el-select" id="event-select" style="width:220px"><option value="">选择运动会</option></select>
          <button type="button" class="el-button el-button--primary" id="btn-generate">自动编排</button>
          <button type="button" class="el-button el-button--success" id="btn-save">保存调整</button>
          <button type="button" class="el-button" id="btn-orderbook">秩序册预览</button>
        </div>
      </div>
      <div class="el-alert el-alert--error" id="conflict-alert" hidden><span></span></div>
      <div class="el-card">
        <div class="el-card__header">赛程表（可手工调整组次、道次、场地与时间）</div>
        <div class="el-card__body">
          <div class="el-table el-table--striped" id="schedule-table"></div>
          <p class="muted mt-10">提示：先「自动编排」生成赛程，再手工调整后「保存调整」；保存时后端会重新执行场地、时间与人员冲突校验，冲突项会显示在上方错误提示中。</p>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228e"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228e"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/admin-meet-schedule.js?v=20261228e"></script>
</body>
</html>
