package com.example.dcfmsdemo.api.service;

import com.example.dcfmsdemo.api.domain.Asset;
import com.example.dcfmsdemo.api.domain.Location;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface LocationService {

    @GET
    @Path("/search/{name}")
    List<Location> search(@PathParam("name") String name);

    @POST
    @Path("/save/")
    Location save(Location location);

}
