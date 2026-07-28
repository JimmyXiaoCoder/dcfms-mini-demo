package com.example.dcfmsdemo.web.web;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.example.dcfmsdemo.api.domain.Asset;
import com.example.dcfmsdemo.api.domain.Site;
import com.example.dcfmsdemo.api.service.AssetService;
import com.example.dcfmsdemo.api.service.SiteService;
import com.example.dcfmsdemo.web.util.SpringBeanUtil;

import jakarta.annotation.PostConstruct;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.model.SelectItem;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 对应真实项目的 AssetViewBean + AssetSaveBean（合并简化）。
 * 页面流程完全对齐：先选 site -> 加载该 site 的资产列表 -> 可搜索/新增/删除。
 */
@Named("assetViewBean")
@ViewScoped
public class AssetViewBean implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final Logger LOG = LoggerFactory.getLogger(AssetViewBean.class);

    private List<SelectItem> siteItems = new ArrayList<>();
    private Integer selectedSiteId;
    private List<Asset> assets = new ArrayList<>();
    private String keyword;
    private Asset newAsset;

    @PostConstruct
    public void init() {
        // 对应真实项目 AssetViewBean.initSite()（真实项目还会按用户权限过滤 site）
        final List<Site> sites = siteService().findAll();
        for (final Site site : sites) {
            siteItems.add(new SelectItem(site.getId(), site.getGlobalId() + " - " + site.getName()));
        }
        if (!sites.isEmpty()) {
            selectedSiteId = sites.get(0).getId();
            loadAssets();
        }
    }

    /** 切换 site（对应真实项目的 onChangeSite） */
    public void onSiteChange() {
        loadAssets();
    }

    public void search() {
        if (selectedSiteId == null) {
            assets = new ArrayList<>();
            return;
        }
        if (keyword == null || keyword.isBlank()) {
            loadAssets();
        } else {
            assets = assetService().search(selectedSiteId, keyword.trim());
        }
    }

    public void prepareNew() {
        newAsset = new Asset();
        newAsset.setServiceStatus("IN_SERVICE");
        final Site site = new Site();
        site.setId(selectedSiteId);
        newAsset.setSite(site);
    }

    /** 对应 wizard 走完五步后 create_form 上的 Save 按钮 */
    public void save() {
        assetService().save(newAsset);
        addMessage(FacesMessage.SEVERITY_INFO, "保存成功：" + newAsset.getDisplayName());
        loadAssets();
    }

    public void delete(final int id) {
        assetService().delete(id);
        addMessage(FacesMessage.SEVERITY_INFO, "已删除资产 " + id);
        loadAssets();
    }

    private void loadAssets() {
        if (selectedSiteId != null) {
            assets = assetService().findBySite(selectedSiteId);
        }
    }

    // ---- 通过 SpringBeanUtil 拿 CXF jaxrs:client 代理（与真实项目 portlet 的用法一致） ----
    private SiteService siteService() {
        return SpringBeanUtil.getBean("siteService", SiteService.class);
    }

    private AssetService assetService() {
        return SpringBeanUtil.getBean("assetService", AssetService.class);
    }

    private void addMessage(final FacesMessage.Severity severity, final String msg) {
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(severity, msg, null));
    }

    public List<SelectItem> getSiteItems() {
        return siteItems;
    }

    public Integer getSelectedSiteId() {
        return selectedSiteId;
    }

    public void setSelectedSiteId(final Integer selectedSiteId) {
        this.selectedSiteId = selectedSiteId;
    }

    public List<Asset> getAssets() {
        return assets;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(final String keyword) {
        this.keyword = keyword;
    }

    public Asset getNewAsset() {
        return newAsset;
    }

    public void setNewAsset(final Asset newAsset) {
        this.newAsset = newAsset;
    }
}
