package com.example.dcfmsdemo.ws.repository.custom;

import java.util.List;

import com.example.dcfmsdemo.api.domain.Asset;

/**
 * 自定义仓储接口（对应真实项目中的 *RepositoryCustom）。
 */
public interface AssetRepositoryCustom {

    List<Asset> findBySiteId(int siteId);

    List<Asset> searchBySiteAndKeyword(int siteId, String keyword);
}
