package com.example.dcfmsdemo.api.service;

import java.util.List;

import com.example.dcfmsdemo.api.domain.Site;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

/**
 * 站点 REST 契约（对应真实项目 dcfms-api 中的服务接口）：
 * 接口 + JAX-RS 注解放在 api 模块，前端（CXF client）与服务端（CXF server）共用。
 * 注意：类级不写 @Path —— 基础路径由服务端 jaxrs:server 与客户端 jaxrs:client 的
 * address 各自提供（与真实项目 asset-management-api 的写法一致），否则客户端会把路径拼重。
 */
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface SiteService {

    @GET
    @Path("/")
    List<Site> findAll();

    @POST
    @Path("/save/")
    Site save(Site site);
}
