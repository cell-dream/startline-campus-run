package com.startline.api.service;

import com.startline.api.entity.College;
import com.startline.api.entity.Major;

import java.util.List;

/** 学院 / 专业业务接口。 */
public interface OrgService {

    List<College> listColleges();

    List<Major> listMajors(long collegeId);
}
