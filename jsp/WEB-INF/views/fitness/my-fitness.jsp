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
        <h2 class="page-title">我的体测成绩</h2>
        <div class="page-toolbar">
          <div class="el-input" style="width:180px"><input class="el-input__inner" id="term-input" value="2026-2027-1" placeholder="学期，如 2026-2027-1" /></div>
          <button type="button" class="el-button el-button--primary" id="btn-query">查询</button>
          <button type="button" class="el-button el-button--success is-plain" id="btn-qr">出示体测二维码</button>
        </div>
      </div>
      <div class="el-card" id="fitness-card">
        <div class="el-card__body">
          <div class="page-header" style="margin-bottom:10px">
            <span class="page-sub" id="term-label"></span>
            <span class="page-sub">总分：<strong id="total-score" style="font-size:20px;color:var(--sl-color-primary)">—</strong></span>
          </div>
          <div id="eligibility-alert"></div>
          <div class="fitness-grid" id="fitness-grid" hidden></div>
          <div class="el-empty" id="fitness-empty" hidden>
            <svg class="el-empty__icon" viewBox="0 0 64 64" fill="none" stroke="currentColor" stroke-width="2"><rect x="10" y="14" width="44" height="36" rx="4"/><path d="M10 26h44M24 14v36"/></svg>
            <div class="el-empty__description">暂无体测成绩</div>
          </div>
          <p class="muted" style="margin-top:12px">成绩由后端按评分标准计算并聚合缓存；如标准调整，成绩会随重算更新。</p>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228h"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228h"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/my-fitness.js?v=20261228h"></script>
</body>
</html>
