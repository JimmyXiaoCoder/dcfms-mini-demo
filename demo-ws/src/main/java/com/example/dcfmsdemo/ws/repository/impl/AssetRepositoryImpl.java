package com.example.dcfmsdemo.ws.repository.impl;

import java.util.List;

import com.example.dcfmsdemo.api.domain.Asset;
import com.example.dcfmsdemo.api.domain.QAsset;
import com.example.dcfmsdemo.ws.repository.custom.AssetRepositoryCustom;
import com.querydsl.jpa.impl.JPAQueryFactory;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * QueryDSL 实现（对应真实项目中的 *RepositoryImpl）。
 * 类名必须是 AssetRepositoryImpl（仓储接口名 + Impl），Spring Data 会自动织入。
 */
public class AssetRepositoryImpl implements AssetRepositoryCustom {

    @PersistenceContext
    private EntityManager em;

    @Override
    public List<Asset> findBySiteId(int siteId) {
        QAsset asset = QAsset.asset;
        return new JPAQueryFactory(em)
                .selectFrom(asset)
                .where(asset.site.id.eq(siteId))
                .orderBy(asset.id.asc())
                .fetch();
    }

    @Override
    public List<Asset> searchBySiteAndKeyword(int siteId, String keyword) {
        QAsset asset = QAsset.asset;
        String like = "%" + keyword.toLowerCase() + "%";
        return new JPAQueryFactory(em)
                .selectFrom(asset)
                .where(asset.site.id.eq(siteId)
                        .and(asset.localAssetId.lower().like(like)
                                .or(asset.displayName.lower().like(like))
                                .or(asset.category.lower().like(like))
                                .or(asset.manufacturer.lower().like(like))
                                .or(asset.productType.lower().like(like))))
                .orderBy(asset.id.asc())
                .fetch();
    }
}
