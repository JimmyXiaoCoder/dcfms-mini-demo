package com.example.dcfmsdemo.ws.service.impl;

import java.util.List;

import com.example.dcfmsdemo.api.domain.Asset;
import com.example.dcfmsdemo.api.domain.Site;
import com.example.dcfmsdemo.api.service.AssetService;
import com.example.dcfmsdemo.ws.repository.AssetRepository;
import com.example.dcfmsdemo.ws.repository.SiteRepository;

import org.hibernate.Hibernate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/**
 * 对应真实项目 dcfms-ws 中的 AssetServiceImpl。
 */
@Transactional(readOnly = true)
public class AssetServiceImpl implements AssetService {

    @Autowired
    private AssetRepository assetRepository;

    @Autowired
    private SiteRepository siteRepository;

    @Override
    public List<Asset> findBySite(int siteId) {
        return touchAll(assetRepository.findBySiteId(siteId));
    }

    @Override
    public List<Asset> search(int siteId, String keyword) {
        return touchAll(assetRepository.searchBySiteAndKeyword(siteId, keyword));
    }

    @Override
    @Transactional
    public Asset save(Asset asset) {
        // 前端传过来的 site 只带 id，先取受管实体再保存，避免游离态关联问题
        if (asset.getSite() != null && asset.getSite().getId() != null) {
            asset.setSite(siteRepository.getReferenceById(asset.getSite().getId()));
        }
        Asset saved = assetRepository.save(asset);
        return touch(saved);
    }

    @Override
    @Transactional
    public void delete(int id) {
        assetRepository.deleteById(id);
    }

    private List<Asset> touchAll(List<Asset> assets) {
        for (Asset asset : assets) {
            touch(asset);
        }
        return assets;
    }

    /**
     * site 是 LAZY 代理，事务结束后 Jackson 序列化会抛 LazyInitializationException；
     * 在事务内触发加载并去代理（对应真实项目里常见的 DTO 初始化处理）。
     */
    private Asset touch(Asset asset) {
        if (asset.getSite() != null) {
            asset.getSite().getName();
            asset.setSite((Site) Hibernate.unproxy(asset.getSite()));
        }
        return asset;
    }
}
