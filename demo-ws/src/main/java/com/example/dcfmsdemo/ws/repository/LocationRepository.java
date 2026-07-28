package com.example.dcfmsdemo.ws.repository;

import com.example.dcfmsdemo.api.domain.Asset;
import com.example.dcfmsdemo.api.domain.Location;
import com.example.dcfmsdemo.ws.repository.custom.AssetRepositoryCustom;
import com.example.dcfmsdemo.ws.repository.custom.LocationRepositoryCustom;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationRepository extends JpaRepository<Location, Integer>, LocationRepositoryCustom {
}
