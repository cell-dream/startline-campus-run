package com.startline.api.dao;

import com.startline.api.entity.College;
import com.startline.api.entity.Major;

import java.util.List;

/** 学院 / 专业数据访问接口。 */
public interface OrgDao {

    List<College> listColleges();

    List<Major> listMajors(long collegeId);

    College findCollegeById(long id);

    Major findMajorById(long id);
}
