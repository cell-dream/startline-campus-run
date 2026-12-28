<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
  <main class="app-main">
    <div class="print-page">
      <div class="print-toolbar no-print">
        <button type="button" class="el-button" id="btn-back">返回公示页</button>
        <button type="button" class="el-button el-button--primary" id="btn-print" disabled>打印</button>
      </div>

      <div class="el-empty" id="print-empty" hidden>
        <svg class="el-empty__icon" viewBox="0 0 64 64" fill="none" stroke="currentColor" stroke-width="2"><rect x="10" y="14" width="44" height="36" rx="4"/><path d="M10 26h44M24 14v36"/></svg>
        <div class="el-empty__description">缺少赛事参数，请从成绩公示页进入</div>
        <button type="button" class="el-button el-button--primary" id="btn-go-publish" style="margin-top:12px">前往成绩公示页</button>
      </div>

      <div class="print-sheet" id="print-sheet" hidden>
        <h1 class="print-sheet__title" id="sheet-title">比赛成绩公示</h1>
        <p class="print-sheet__sub" id="sheet-sub">StartLine 校园体育综合服务平台</p>
        <div class="el-table el-table--striped" id="print-table"></div>
        <div class="print-footer">生成时间：<span id="generated-at"></span> · StartLine 校园体育综合服务平台</div>
      </div>
    </div>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228h"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228h"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/result-print.js?v=20261228h"></script>
</body>
</html>
