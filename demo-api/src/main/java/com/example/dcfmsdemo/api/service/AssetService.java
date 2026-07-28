package com.example.dcfmsdemo.api.service;

import java.util.List;

import com.example.dcfmsdemo.api.domain.Asset;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

/**
 * 资产 REST 契约（对应真实项目 dcfms-api 中的 AssetService）。
 * 类级不写 @Path，原因同 SiteService。
 */
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface AssetService {

    @GET
    @Path("/by-site/{siteId}/")
    List<Asset> findBySite(@PathParam("siteId") int siteId);

    /** 演示 QueryDSL 模糊搜索 */
    @GET
    @Path("/search/{siteId}/{keyword}/")
    List<Asset> search(@PathParam("siteId") int siteId, @PathParam("keyword") String keyword);

    @POST
    @Path("/save/")
    Asset save(Asset asset);

    @POST
    @Path("/delete/{id}/")
    void delete(@PathParam("id") int id);
}
