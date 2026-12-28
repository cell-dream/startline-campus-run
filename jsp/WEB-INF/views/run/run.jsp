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
        <h2 class="page-title">阳光长跑</h2>
        <span class="page-sub">提交跑步记录，审核通过后计入学期任务进度</span>
      </div>

      <div class="fitness-grid" id="task-cards"></div>
      <div class="el-empty" id="task-empty" hidden>
        <svg class="el-empty__icon" viewBox="0 0 64 64" fill="none" stroke="currentColor" stroke-width="2"><rect x="10" y="14" width="44" height="36" rx="4"/><path d="M10 26h44M24 14v36"/></svg>
        <div class="el-empty__description">暂无可用的跑步任务</div>
      </div>

      <div class="el-card">
        <div class="el-card__header">提交跑步记录</div>
        <div class="el-card__body">
          <form id="run-form" class="el-form" autocomplete="off">
            <div class="el-row" style="gap:0">
              <div class="el-col el-col--md-12">
                <div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">跑步任务</label><div class="el-form-item__content"><select class="el-select" name="taskId" id="run-task"><option value="">请选择任务</option></select></div></div>
              </div>
              <div class="el-col el-col--md-12">
                <div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">跑步路线</label><div class="el-form-item__content"><select class="el-select" name="routeId" id="run-route"><option value="">请选择路线</option></select></div></div>
              </div>
              <div class="el-col el-col--md-12">
                <div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">开始时间</label><div class="el-form-item__content"><input class="el-input__inner" type="datetime-local" step="1" name="startTime" /></div></div>
              </div>
              <div class="el-col el-col--md-12">
                <div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">结束时间</label><div class="el-form-item__content"><input class="el-input__inner" type="datetime-local" step="1" name="endTime" /></div></div>
              </div>
              <div class="el-col el-col--md-12">
                <div class="el-form-item"><label class="el-form-item__label" style="width:100px">本次里程(km)</label><div class="el-form-item__content"><div class="el-input-number" data-step="0.5" data-precision="2"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="distanceKm" min="0" max="50" step="0.5" value="2" /><button type="button" class="el-input-number__increase">+</button></div></div></div>
              </div>
              <div class="el-col el-col--md-12">
                <div class="el-form-item"><label class="el-form-item__label" style="width:100px">打卡点</label><div class="el-form-item__content"><div id="checkpoint-box"><span class="muted">请先选择包含打卡点的路线</span></div></div></div>
              </div>
            </div>
            <div class="form-actions">
              <button type="button" class="el-button el-button--primary" id="btn-submit-run">提交记录</button>
            </div>
          </form>
        </div>
      </div>

      <div class="el-card">
        <div class="el-card__header">我的跑步记录</div>
        <div class="el-card__body">
          <div class="el-table el-table--striped" id="run-record-table"></div>
          <p class="muted mt-10">异常类型参考：配速超阈 / 打卡缺序 / 里程超限 / 时间窗异常；异常记录由管理员判定无效或恢复待审核。</p>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228i"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228i"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/run-record.js?v=20261228i"></script>
</body>
</html>
