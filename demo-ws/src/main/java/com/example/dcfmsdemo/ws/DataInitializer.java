package com.example.dcfmsdemo.ws;

import com.example.dcfmsdemo.api.domain.Asset;
import com.example.dcfmsdemo.api.domain.Site;
import com.example.dcfmsdemo.ws.repository.AssetRepository;
import com.example.dcfmsdemo.ws.repository.SiteRepository;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 示例数据初始化：site 表为空时插入演示数据
 * （数据风格呼应真实系统截图：JP25-TK7 / JP26-TK8 站点，AC-ACE-IRAH 类别等）。
 */
public class DataInitializer implements InitializingBean {

    @Autowired
    private SiteRepository siteRepository;

    @Autowired
    private AssetRepository assetRepository;

    @Override
    public void afterPropertiesSet() {
        if (siteRepository.count() > 0) {
            return;
        }

        Site tk7 = new Site();
        tk7.setGlobalId("JP25-TK7");
        tk7.setName("JP25-TK7");
        tk7 = siteRepository.save(tk7);

        Site tk8 = new Site();
        tk8.setGlobalId("JP26-TK8");
        tk8.setName("JP26-TK8");
        tk8 = siteRepository.save(tk8);

        assetRepository.save(buildAsset("AC-ACE-IRAH-001", "CRAC Unit 001", "AC-ACE-IRAH",
                "ABB", "crac-demo-001", "IN_SERVICE", tk7));
        assetRepository.save(buildAsset("AC-ACE-IRAH-002", "CRAC Unit 002", "AC-ACE-IRAH",
                "ABB", "crac-demo-002", "IN_SERVICE", tk7));
        assetRepository.save(buildAsset("PDU-MAIN-001", "Main PDU 001", "PDU",
                "Schneider Electric", "pdu-demo-001", "OUT_OF_SERVICE", tk8));
    }

    private Asset buildAsset(String localAssetId, String displayName, String category,
                             String manufacturer, String productType, String serviceStatus, Site site) {
        Asset asset = new Asset();
        asset.setLocalAssetId(localAssetId);
        asset.setDisplayName(displayName);
        asset.setCategory(category);
        asset.setManufacturer(manufacturer);
        asset.setProductType(productType);
        asset.setServiceStatus(serviceStatus);
        asset.setSite(site);
        return asset;
    }
}
