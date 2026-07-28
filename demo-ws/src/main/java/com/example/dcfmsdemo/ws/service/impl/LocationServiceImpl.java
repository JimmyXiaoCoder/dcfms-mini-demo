package com.example.dcfmsdemo.ws.service.impl;


import com.example.dcfmsdemo.api.domain.Location;
import com.example.dcfmsdemo.api.service.LocationService;
import com.example.dcfmsdemo.ws.repository.LocationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Transactional(readOnly = true)
public class LocationServiceImpl implements LocationService {

    @Autowired
    private LocationRepository locationRepository;

    @Override
    public List<Location> search(String name) {
        return List.of();
    }

    @Override
    public Location save(Location location) {
        return null;
    }
}
