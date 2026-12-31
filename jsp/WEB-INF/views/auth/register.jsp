<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body class="login-register-page">
  <%@ include file="/WEB-INF/views/common/header.jspf" %>
  <main class="app-main">
    <section class="page">
      <div class="auth-card" style="max-width: 760px; margin: 20px auto">
        <div class="auth-brand">
          <h1 class="auth-brand__title">学生注册</h1>
          <p class="auth-brand__sub">创建 StartLine 账号，开始报名校园体育赛事</p>
          <ul class="auth-brand__points">
            <li>学号、姓名与学院信息需真实填写</li>
            <li>密码至少 6 位，请妥善保管</li>
            <li>注册后即可登录报名赛事与提交长跑记录</li>
          </ul>
          <p class="auth-brand__demo">
            已有账号？<a href="${pageContext.request.contextPath}/login" style="color: #fbbf24">返回登录</a>
          </p>
        </div>
        <div class="auth-form">
          <form id="register-form" class="el-form" autocomplete="off">
            <div class="el-form-item is-required">
              <label class="el-form-item__label" style="width:88px">用户名</label>
              <div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="username" placeholder="4-20 位登录账号" /></div></div>
            </div>
            <div class="el-form-item is-required">
              <label class="el-form-item__label" style="width:88px">密码</label>
              <div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" type="password" name="password" placeholder="6-32 位" /></div></div>
            </div>
            <div class="el-form-item is-required">
              <label class="el-form-item__label" style="width:88px">确认密码</label>
              <div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" type="password" name="confirmPassword" placeholder="再次输入密码" /></div></div>
            </div>
            <div class="el-form-item is-required">
              <label class="el-form-item__label" style="width:88px">真实姓名</label>
              <div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="realName" placeholder="请输入姓名" /></div></div>
            </div>
            <div class="el-form-item is-required">
              <label class="el-form-item__label" style="width:88px">学号</label>
              <div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="studentNo" placeholder="4-20 位数字或字母" /></div></div>
            </div>
            <div class="el-form-item">
              <label class="el-form-item__label" style="width:88px">性别</label>
              <div class="el-form-item__content">
                <div class="el-radio-group">
                  <label class="el-radio"><input type="radio" name="gender" value="1" checked /><span>男</span></label>
                  <label class="el-radio"><input type="radio" name="gender" value="2" /><span>女</span></label>
                </div>
              </div>
            </div>
            <div class="el-form-item is-required">
              <label class="el-form-item__label" style="width:88px">学院</label>
              <div class="el-form-item__content"><select class="el-select" name="collegeId" id="reg-college"><option value="">请选择学院</option></select></div>
            </div>
            <div class="el-form-item is-required">
              <label class="el-form-item__label" style="width:88px">专业</label>
              <div class="el-form-item__content"><select class="el-select" name="majorId" id="reg-major"><option value="">请先选择学院</option></select></div>
            </div>
            <div class="el-form-item is-required">
              <label class="el-form-item__label" style="width:88px">班级</label>
              <div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="className" placeholder="如：软件技术2501" /></div></div>
            </div>
            <div class="el-form-item is-required">
              <label class="el-form-item__label" style="width:88px">手机号</label>
              <div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="phone" maxlength="11" placeholder="请输入手机号" /></div></div>
            </div>
            <button type="button" class="el-button el-button--primary" id="btn-register" data-submit-form>提交注册</button>
          </form>
        </div>
      </div>
    </section>
  </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/common.js?v=20261231a"></script>
  <script src="${pageContext.request.contextPath}/static/js/slider-captcha.js?v=20261229a"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/register.js?v=20261229a"></script>
</body>
</html>
