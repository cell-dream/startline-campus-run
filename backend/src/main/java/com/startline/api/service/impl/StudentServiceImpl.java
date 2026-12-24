package com.startline.api.service.impl;

import com.startline.api.common.ApiException;
import com.startline.api.common.Pages;
import com.startline.api.common.Values;
import com.startline.api.dao.OrgDao;
import com.startline.api.dao.StudentDao;
import com.startline.api.dao.impl.OrgDaoImpl;
import com.startline.api.dao.impl.StudentDaoImpl;
import com.startline.api.entity.College;
import com.startline.api.entity.Major;
import com.startline.api.service.StudentService;
import com.startline.api.util.PasswordUtil;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** 学生管理业务：后台列表分页 + 组合查询 + 新增/编辑/启禁用，后端重新校验所有字段。 */
public class StudentServiceImpl implements StudentService {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_]{4,20}$");
    private static final Pattern STUDENT_NO = Pattern.compile("^[A-Za-z0-9]{4,20}$");
    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final String DEFAULT_PASSWORD = "123456";

    private final StudentDao studentDao = new StudentDaoImpl();
    private final OrgDao orgDao = new OrgDaoImpl();

    @Override
    public Map<String, Object> page(int page, int size, String keyword, Long collegeId, Long majorId, Integer status) {
        if (collegeId != null && collegeId <= 0) {
            throw ApiException.badRequest("学院 ID 不合法");
        }
        if (majorId != null && majorId <= 0) {
            throw ApiException.badRequest("专业 ID 不合法");
        }
        if (status != null && status != 0 && status != 1) {
            throw ApiException.badRequest("学生状态不合法");
        }
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Map<String, Object> result = studentDao.page(safePage, safeSize, keyword, collegeId, majorId, status);
        long total = ((Number) result.get("total")).longValue();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> list = (List<Map<String, Object>>) result.get("list");
        return Pages.of(safePage, safeSize, total, list);
    }

    @Override
    public Map<String, Object> save(Long id, Map<String, Object> body) {
        String username = required(body, "username", "请输入登录账号");
        if (!USERNAME.matcher(username).matches()) {
            throw ApiException.badRequest("登录账号为 4-20 位字母、数字或下划线");
        }
        String realName = required(body, "realName", "请输入真实姓名");
        if (realName.length() > 32) {
            throw ApiException.badRequest("真实姓名不能超过 32 个字符");
        }
        String studentNo = required(body, "studentNo", "请输入学号");
        if (!STUDENT_NO.matcher(studentNo).matches()) {
            throw ApiException.badRequest("学号为 4-20 位数字或字母");
        }
        Integer gender = Values.intVal(body, "gender");
        if (gender == null || (gender != 1 && gender != 2)) {
            throw ApiException.badRequest("请选择正确的性别");
        }
        Long collegeId = Values.longVal(body, "collegeId");
        if (collegeId == null || collegeId <= 0) {
            throw ApiException.badRequest("请选择学院");
        }
        Long majorId = Values.longVal(body, "majorId");
        if (majorId == null || majorId <= 0) {
            throw ApiException.badRequest("请选择专业");
        }
        String className = required(body, "className", "请输入班级");
        if (className.length() > 32) {
            throw ApiException.badRequest("班级名称不能超过 32 个字符");
        }
        String phone = required(body, "phone", "请输入手机号");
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
        if (id != null) {
            if (id <= 0) {
                throw ApiException.badRequest("学生 ID 不合法");
            }
            if (studentDao.findById(id) == null) {
                throw ApiException.notFound("学生不存在");
            }
        }
        if (studentDao.existsUsername(username, id)) {
            throw ApiException.business("登录账号已被占用");
        }
        if (studentDao.existsStudentNo(studentNo, id)) {
            throw ApiException.business("该学号已存在");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("username", username);
        data.put("realName", realName);
        data.put("studentNo", studentNo);
        data.put("gender", gender);
        data.put("collegeId", collegeId);
        data.put("majorId", majorId);
        data.put("className", className);
        data.put("phone", phone);
        if (id == null) {
            String salt = PasswordUtil.newSalt();
            data.put("salt", salt);
            data.put("password", PasswordUtil.hash(salt, DEFAULT_PASSWORD));
            id = studentDao.insert(data);
            Map<String, Object> view = studentDao.findById(id);
            if (view != null) {
                view.put("defaultPassword", DEFAULT_PASSWORD);
            }
            return view;
        }
        studentDao.update(id, data);
        return studentDao.findById(id);
    }

    @Override
    public Map<String, Object> changeStatus(long id, int status) {
        if (id <= 0) {
            throw ApiException.badRequest("学生 ID 不合法");
        }
        if (status != 0 && status != 1) {
            throw ApiException.badRequest("学生状态不合法");
        }
        if (studentDao.findById(id) == null) {
            throw ApiException.notFound("学生不存在");
        }
        studentDao.updateStatus(id, status);
        return studentDao.findById(id);
    }

    private static String required(Map<String, Object> body, String key, String message) {
        String value = Values.str(body, key);
        if (value == null || value.trim().isEmpty()) {
            throw ApiException.badRequest(message);
        }
        return value.trim();
    }
}
