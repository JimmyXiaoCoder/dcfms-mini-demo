package com.example.dcfmsdemo.ws.service.impl;

import java.util.List;

import com.example.dcfmsdemo.api.domain.Site;
import com.example.dcfmsdemo.api.service.SiteService;
import com.example.dcfmsdemo.ws.repository.SiteRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

/**
 * 对应真实项目 dcfms-ws 中的 SiteServiceImpl。
 */
@Transactional(readOnly = true)
public class SiteServiceImpl implements SiteService {

    @Autowired
    private SiteRepository siteRepository;

    @Override
    public List<Site> findAll() {
        return siteRepository.findAll(Sort.by("id"));
    }

    @Override
    @Transactional
    public Site save(Site site) {
        return siteRepository.save(site);
    }
}
