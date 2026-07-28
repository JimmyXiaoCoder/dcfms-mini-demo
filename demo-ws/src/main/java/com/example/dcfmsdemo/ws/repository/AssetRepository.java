package com.example.dcfmsdemo.ws.repository;

import com.example.dcfmsdemo.api.domain.Asset;
import com.example.dcfmsdemo.ws.repository.custom.AssetRepositoryCustom;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 对应真实项目 dcfms-ws 中的 AssetRepository：
 * JpaRepository 提供 CRUD，自定义接口承载 QueryDSL 查询。
 */
public interface AssetRepository extends JpaRepository<Asset, Integer>, AssetRepositoryCustom {
}
