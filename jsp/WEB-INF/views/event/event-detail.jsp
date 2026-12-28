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
    <section class="page" id="event-detail-page">
      <div class="page-header">
        <h2 class="page-title" id="detail-title">赛事详情</h2>
        <div class="page-toolbar"><button type="button" class="el-button" id="btn-back">返回</button></div>
      </div>

      <div class="el-empty" id="detail-empty" hidden>
        <svg class="el-empty__icon" viewBox="0 0 64 64" fill="none" stroke="currentColor" stroke-width="2"><rect x="10" y="14" width="44" height="36" rx="4"/><path d="M10 26h44M24 14v36"/></svg>
        <div class="el-empty__description">赛事不存在或已下架</div>
      </div>

      <div id="detail-body" hidden>
        <div class="el-card" style="margin-bottom:16px">
          <div class="el-card__body">
            <table class="el-descriptions__table">
              <tbody>
                <tr><th class="el-descriptions__label">赛事类型</th><td id="d-type">—</td><th class="el-descriptions__label">赛事状态</th><td id="d-status">—</td></tr>
                <tr><th class="el-descriptions__label">比赛地点</th><td id="d-location">—</td><th class="el-descriptions__label">比赛日期</th><td id="d-date">—</td></tr>
                <tr><th class="el-descriptions__label">报名开始</th><td id="d-sign-start">—</td><th class="el-descriptions__label">报名截止</th><td id="d-sign-end">—</td></tr>
                <tr><th class="el-descriptions__label">赛事说明</th><td id="d-desc" colspan="3">—</td></tr>
              </tbody>
            </table>
          </div>
        </div>

        <div class="el-card" style="margin-bottom:16px">
          <div class="el-card__header">报名组别</div>
          <div class="el-card__body">
            <div class="el-table el-table--striped" id="group-table"></div>
          </div>
        </div>

        <div class="el-card">
          <div class="el-card__header">报名信息</div>
          <div class="el-card__body">
            <div class="el-alert el-alert--warning" id="reg-alert" hidden><span>当前赛事不在报名中状态，提交可能被后端拒绝。</span></div>
            <form id="reg-form" class="el-form" autocomplete="off">
              <div class="el-form-item">
                <label class="el-form-item__label" style="width:110px">报名组别</label>
                <div class="el-form-item__content"><span id="selected-group" class="muted">请先在上方组别表中选择组别</span></div>
              </div>
              <div class="el-form-item is-required">
                <label class="el-form-item__label" style="width:110px">紧急联系人</label>
                <div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="emergencyName" placeholder="请输入紧急联系人姓名" /></div></div>
              </div>
              <div class="el-form-item is-required">
                <label class="el-form-item__label" style="width:110px">联系电话</label>
                <div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="emergencyPhone" maxlength="11" placeholder="请输入紧急联系人手机号" /></div></div>
              </div>
              <div class="el-form-item is-required">
                <label class="el-form-item__label" style="width:110px">服装尺码</label>
                <div class="el-form-item__content">
                  <select class="el-select" name="clothesSize" style="width:160px">
                    <option value="S">S</option><option value="M" selected>M</option><option value="L">L</option><option value="XL">XL</option>
                  </select>
                </div>
              </div>
              <div class="el-form-item is-required">
                <label class="el-form-item__label" style="width:110px"></label>
                <div class="el-form-item__content"><label class="el-checkbox"><input type="checkbox" name="agree" /><span>我已阅读并同意《参赛免责声明》</span></label></div>
              </div>
              <div class="form-actions" style="justify-content: flex-start">
                <button type="button" class="el-button el-button--primary" id="btn-submit-reg" data-submit-form disabled>提交报名</button>
                <button type="button" class="el-button" id="btn-back-list">返回列表</button>
              </div>
            </form>
          </div>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228f"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228f"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/event-detail.js?v=20261228f"></script>
</body>
</html>
