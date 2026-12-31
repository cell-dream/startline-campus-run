package com.startline.api.service.impl;

import com.startline.api.common.ApiException;
import com.startline.api.common.Values;
import com.startline.api.dao.OrgDao;
import com.startline.api.dao.UserDao;
import com.startline.api.dao.impl.OrgDaoImpl;
import com.startline.api.dao.impl.UserDaoImpl;
import com.startline.api.entity.College;
import com.startline.api.entity.Major;
import com.startline.api.entity.User;
import com.startline.api.service.UserService;
import com.startline.api.util.PasswordUtil;

import java.sql.SQLException;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 用户业务实现：后端重新校验全部注册/登录参数，不信任前端数据。
 */
public class UserServiceImpl implements UserService {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_]{4,20}$");
    private static final Pattern STUDENT_NO = Pattern.compile("^[A-Za-z0-9]{4,20}$");
    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");

    private final UserDao userDao = new UserDaoImpl();
    private final OrgDao orgDao = new OrgDaoImpl();

    @Override
    public User register(Map<String, Object> body) {
        String username = required(body, "username", "请输入用户名").trim();
        String password = Values.str(body, "password");
        String realName = required(body, "realName", "请输入真实姓名").trim();
        String studentNo = required(body, "studentNo", "请输入学号").trim();
        Integer gender = Values.intVal(body, "gender");
        Long collegeId = Values.longVal(body, "collegeId");
        Long majorId = Values.longVal(body, "majorId");
        String className = required(body, "className", "请输入班级").trim();
        String phone = required(body, "phone", "请输入手机号").trim();

        if (!USERNAME.matcher(username).matches()) {
            throw ApiException.badRequest("用户名为 4-20 位字母、数字或下划线");
        }
        if (password == null || password.isBlank()) {
            throw ApiException.badRequest("请输入密码");
        }
        if (password.length() < 6 || password.length() > 32) {
            throw ApiException.badRequest("密码长度为 6-32 位");
        }
        if (realName.length() > 32) {
            throw ApiException.badRequest("真实姓名不能超过 32 个字符");
        }
        if (!STUDENT_NO.matcher(studentNo).matches()) {
            throw ApiException.badRequest("学号为 4-20 位数字或字母");
        }
        if (gender == null || (gender != 1 && gender != 2)) {
            throw ApiException.badRequest("请选择正确的性别");
        }
        if (collegeId == null || collegeId <= 0) {
            throw ApiException.badRequest("请选择学院");
        }
        if (majorId == null || majorId <= 0) {
            throw ApiException.badRequest("请选择专业");
        }
        if (className.length() > 32) {
            throw ApiException.badRequest("班级名称不能超过 32 个字符");
        }
        if (!PHONE.matcher(phone).matches()) {
            throw ApiException.badRequest("手机号格式不正确");
        }

        College college = orgDao.findCollegeById(collegeId);
        if (college == null || college.getStatus() == null || college.getStatus() != 1) {
            throw ApiException.badRequest("学院不存在或已停用");
        }
        Major major = orgDao.findMajorById(majorId);
        if (major == null || major.getStatus() == null || major.getStatus() != 1
                || major.getCollegeId() == null || !major.getCollegeId().equals(collegeId)) {
            throw ApiException.badRequest("专业不存在或不属于所选学院");
        }
        if (userDao.existsUsername(username)) {
            throw ApiException.business("用户名已被占用");
        }
        if (userDao.existsStudentNo(studentNo)) {
            throw ApiException.business("该学号已注册");
        }

        User user = new User();
        user.setUsername(username);
        String salt = PasswordUtil.newSalt();
        user.setSalt(salt);
        user.setPassword(PasswordUtil.hash(salt, password));
        user.setRealName(realName);
        user.setStudentNo(studentNo);
        user.setGender(gender);
        user.setCollegeId(collegeId);
        user.setMajorId(majorId);
        user.setClassName(className);
        user.setPhone(phone);
        user.setAvatar(null);
        // 注册用户固定为学生角色、正常状态，忽略前端传入的 role/status/id
        user.setRole(0);
        user.setStatus(1);
        try {
            userDao.insert(user);
        } catch (RuntimeException e) {
            if (isDuplicateKey(e)) {
                throw ApiException.business("用户名或学号已存在");
            }
            throw e;
        }
        return user;
    }

    @Override
    public User login(String account, String password) {
        if (account == null || account.isBlank() || password == null || password.isBlank()) {
            throw ApiException.badRequest("请输入账号和密码");
        }
        String key = account.trim();
        if (key.length() > 32 || password.length() > 64) {
            throw ApiException.badRequest("账号或密码格式不正确");
        }
        User user = userDao.findByAccount(key);
        if (user == null || !PasswordUtil.matches(user.getSalt(), password, user.getPassword())) {
            throw ApiException.business("账号或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw ApiException.business("账号已被禁用，请联系管理员");
        }
        userDao.updateLastLogin(user.getId());
        return user;
    }

    @Override
    public User findById(long id) {
        if (id <= 0) {
            return null;
        }
        return userDao.findById(id);
    }

    @Override
    public User updateProfile(long userId, Map<String, Object> body) {
        User user = userDao.findById(userId);
        if (user == null) {
            throw ApiException.notFound("用户不存在");
        }
        String realName = required(body, "realName", "请输入真实姓名").trim();
        if (realName.length() > 32) {
            throw ApiException.badRequest("真实姓名不能超过 32 个字符");
        }
        String phone = required(body, "phone", "请输入手机号").trim();
        if (!PHONE.matcher(phone).matches()) {
            throw ApiException.badRequest("手机号格式不正确");
        }
        String className = Values.str(body, "className");
        className = className == null ? "" : className.trim();
        if (className.length() > 32) {
            throw ApiException.badRequest("班级名称不能超过 32 个字符");
        }
        userDao.updateProfile(userId, realName, phone, className.isEmpty() ? null : className);
        return userDao.findById(userId);
    }

    @Override
    public void changePassword(long userId, String oldPassword, String newPassword) {
        if (oldPassword == null || oldPassword.isBlank()) {
            throw ApiException.badRequest("请输入原密码");
        }
        if (newPassword == null || newPassword.isBlank()) {
            throw ApiException.badRequest("请输入新密码");
        }
        if (newPassword.length() < 6 || newPassword.length() > 32) {
            throw ApiException.badRequest("新密码长度为 6-32 位");
        }
        User user = userDao.findById(userId);
        if (user == null) {
            throw ApiException.notFound("用户不存在");
        }
        if (!PasswordUtil.matches(user.getSalt(), oldPassword, user.getPassword())) {
            throw ApiException.business("原密码不正确");
        }
        if (oldPassword.equals(newPassword)) {
            throw ApiException.badRequest("新密码不能与原密码相同");
        }
        String salt = PasswordUtil.newSalt();
        userDao.updatePassword(userId, salt, PasswordUtil.hash(salt, newPassword));
    }

    private static String required(Map<String, Object> body, String key, String message) {
        String value = Values.str(body, key);
        if (value == null || value.trim().isEmpty()) {
            throw ApiException.badRequest(message);
        }
        return value;
    }

    private static boolean isDuplicateKey(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sql) {
                if ("23000".equals(sql.getSQLState()) || sql.getErrorCode() == 1062) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }
}
