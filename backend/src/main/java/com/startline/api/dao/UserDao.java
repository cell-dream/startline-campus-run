package com.startline.api.dao;

import com.startline.api.entity.User;

/** 用户数据访问接口：所有 SQL 都通过 PreparedStatement 执行。 */
public interface UserDao {

    /** 按用户名或学号查询用户（包含密码摘要与盐值，仅供服务端校验）。 */
    User findByAccount(String account);

    User findById(long id);

    boolean existsUsername(String username);

    boolean existsStudentNo(String studentNo);

    /** 插入学生账号，返回自增主键。 */
    long insert(User user);

    void updateLastLogin(long id);

    /** 修改当前用户可编辑资料（姓名、手机号、班级）。 */
    void updateProfile(long id, String realName, String phone, String className);

    /** 更新密码盐值与摘要。 */
    void updatePassword(long id, String salt, String password);
}
