package com.startline.api.service;

import com.startline.api.entity.User;

import java.util.Map;

/** 用户业务接口：注册、登录、查询当前用户。 */
public interface UserService {

    User register(Map<String, Object> body);

    User login(String account, String password);

    User findById(long id);

    User updateProfile(long userId, Map<String, Object> body);

    void changePassword(long userId, String oldPassword, String newPassword);
}
