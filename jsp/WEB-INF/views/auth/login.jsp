<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
  <%@ include file="/WEB-INF/views/common/header.jspf" %>
  <main class="app-main">
    <section class="auth-page">
      <div class="auth-card">
        <div class="auth-brand">
          <h1 class="auth-brand__title">
            <img class="auth-brand__logo" src="${pageContext.request.contextPath}/static/img/login-mark.svg" alt="StartLine" />
          </h1>
          <p class="auth-brand__sub">校园体育综合服务平台</p>
          <ul class="auth-brand__points">
            <li>校园路跑、阳光长跑、体测与运动会在线报名</li>
            <li>检录签到、成绩查询与排名一目了然</li>
            <li>管理员在线审核、编排与数据统计</li>
          </ul>
          <p class="auth-brand__demo">
            演示账号（密码 123456）<br />
            管理员 admin · 裁判 referee · 学生 20250101
          </p>
        </div>
        <div class="auth-form">
          <h2 class="auth-form__title">登录</h2>
          <form id="login-form" class="el-form el-form--label-top" autocomplete="off">
            <div class="el-form-item is-required">
              <label class="el-form-item__label">账号</label>
              <div class="el-form-item__content">
                <div class="el-input"><input class="el-input__inner" name="username" placeholder="请输入学号或用户名" autocomplete="username" /></div>
              </div>
            </div>
            <div class="el-form-item is-required">
              <label class="el-form-item__label">密码</label>
              <div class="el-form-item__content">
                <div class="el-input"><input class="el-input__inner" type="password" name="password" placeholder="请输入密码" autocomplete="current-password" /></div>
              </div>
            </div>
            <button type="button" class="el-button el-button--primary auth-form__submit" id="btn-login" data-submit-form>登 录</button>
          </form>
          <p class="auth-form__foot">还没有账号？<a href="${pageContext.request.contextPath}/register">去注册</a></p>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261228j"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261228j"></script>
  <script src="${pageContext.request.contextPath}/static/js/slider-captcha.js?v=20261228j"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/login.js?v=20261228j"></script>
</body>
</html>
