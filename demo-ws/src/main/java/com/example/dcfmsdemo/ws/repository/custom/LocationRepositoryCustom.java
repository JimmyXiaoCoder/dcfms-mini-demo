package com.example.dcfmsdemo.ws.repository.custom;

import com.example.dcfmsdemo.api.domain.Location;

import java.util.List;

public interface LocationRepositoryCustom {

    List<Location> findByLocationId(int locationId);
}
