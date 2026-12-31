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
    <section class="page" id="profile-page">
      <div class="page-header">
        <h2 class="page-title">个人中心</h2>
        <span class="page-sub">角色：<span id="profile-role">—</span></span>
      </div>
      <div class="el-row" style="gap:16px 0">
        <div class="el-col el-col--md-12">
          <div class="el-card">
            <div class="el-card__header">基本资料</div>
            <div class="el-card__body">
              <div class="page-toolbar block-gap" style="margin-bottom: 12px">
                <div class="el-avatar" id="profile-avatar">S</div>
                <div class="upload-file">
                  <label class="el-upload">
                    <input type="file" id="avatar-file" accept="image/png,image/jpeg" />
                    <span class="el-button el-button--primary is-plain">上传头像</span>
                  </label>
                  <span class="upload-file__name" id="avatar-name" hidden></span>
                  <span class="upload-file__tip">仅支持 JPG / JPEG / PNG，不超过 2MB</span>
                </div>
              </div>
              <form id="profile-form" class="el-form" autocomplete="off">
                <div class="el-form-item"><label class="el-form-item__label" style="width:80px">账号</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" id="pf-username" disabled /></div></div></div>
                <div class="el-form-item"><label class="el-form-item__label" style="width:80px">学号</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" id="pf-studentNo" disabled placeholder="管理员无学号" /></div></div></div>
                <div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">真实姓名</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="realName" placeholder="请输入真实姓名" /></div></div></div>
                <div class="el-form-item"><label class="el-form-item__label" style="width:80px">学院</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" id="pf-college" disabled placeholder="—" /></div></div></div>
                <div class="el-form-item"><label class="el-form-item__label" style="width:80px">专业</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" id="pf-major" disabled placeholder="—" /></div></div></div>
                <div class="el-form-item"><label class="el-form-item__label" style="width:80px">班级</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="className" placeholder="请输入班级" /></div></div></div>
                <div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">手机号</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="phone" maxlength="11" placeholder="请输入手机号" /></div></div></div>
                <div class="form-actions">
                  <button type="button" class="el-button el-button--primary" id="btn-save-profile">保存资料</button>
                </div>
              </form>
            </div>
          </div>
        </div>
        <div class="el-col el-col--md-12">
          <div class="el-card">
            <div class="el-card__header">修改密码</div>
            <div class="el-card__body">
              <form id="password-form" class="el-form" autocomplete="off">
                <div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">原密码</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" type="password" name="oldPassword" placeholder="请输入原密码" /></div></div></div>
                <div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">新密码</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" type="password" name="newPassword" placeholder="6-32 位新密码" /></div></div></div>
                <div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">确认密码</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" type="password" name="confirmPassword" placeholder="再次输入新密码" /></div></div></div>
                <div class="el-alert el-alert--info"><span>修改密码后当前登录将失效，需要重新登录。</span></div>
                <div class="form-actions">
                  <button type="button" class="el-button el-button--primary" id="btn-save-password">修改密码</button>
                </div>
              </form>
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
  <script src="${pageContext.request.contextPath}/static/js/pages/profile.js?v=20261229b"></script>
</body>
</html>
