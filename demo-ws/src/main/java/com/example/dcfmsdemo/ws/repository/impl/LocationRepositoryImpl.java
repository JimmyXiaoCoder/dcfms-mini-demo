package com.example.dcfmsdemo.ws.repository.impl;

import com.example.dcfmsdemo.api.domain.Location;
import com.example.dcfmsdemo.api.domain.QLocation;
import com.example.dcfmsdemo.ws.repository.LocationRepository;
import com.example.dcfmsdemo.ws.repository.custom.LocationRepositoryCustom;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;

public class LocationRepositoryImpl implements LocationRepositoryCustom {

    @PersistenceContext
    private EntityManager em;

    @Override
    public List<Location> findByLocationId(int locationId) {
        QLocation location = QLocation.location;
        return new JPAQueryFactory(em)
                .selectFrom(location)
                .where(location.id.eq(locationId))
                .orderBy(location.id.asc())
                .fetch();
    }
}
