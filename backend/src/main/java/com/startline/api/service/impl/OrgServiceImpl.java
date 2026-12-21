package com.startline.api.service.impl;

import com.startline.api.dao.OrgDao;
import com.startline.api.dao.impl.OrgDaoImpl;
import com.startline.api.entity.College;
import com.startline.api.entity.Major;
import com.startline.api.service.OrgService;

import java.util.List;

/** 学院 / 专业业务实现。 */
public class OrgServiceImpl implements OrgService {

    private final OrgDao orgDao = new OrgDaoImpl();

    @Override
    public List<College> listColleges() {
        return orgDao.listColleges();
    }

    @Override
    public List<Major> listMajors(long collegeId) {
        if (collegeId <= 0) {
            return List.of();
        }
        return orgDao.listMajors(collegeId);
    }
}
