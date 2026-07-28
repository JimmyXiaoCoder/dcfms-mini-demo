package com.example.dcfmsdemo.ws.repository;

import com.example.dcfmsdemo.api.domain.Site;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 对应真实项目 dcfms-ws 中的 SiteRepository。
 */
public interface SiteRepository extends JpaRepository<Site, Integer> {
}
