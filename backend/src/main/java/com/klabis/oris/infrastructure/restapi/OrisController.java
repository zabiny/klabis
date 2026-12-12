package com.klabis.oris.infrastructure.restapi;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.oris.OrisEventSummary;
import com.klabis.oris.OrisImportApi;
import com.klabis.oris.application.OrisEventImportQuery;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@OrisIntegrationComponent
@RestController
@PrimaryAdapter
@RequestMapping(produces = MediaType.APPLICATION_JSON_VALUE)
public class OrisController implements OrisImportApi {

    private final OrisEventImportQuery orisEventImportQuery;

    OrisController(OrisEventImportQuery orisEventImportQuery) {
        this.orisEventImportQuery = orisEventImportQuery;
    }

    @Override
    public ResponseEntity<List<OrisEventSummary>> listOrisEvents(List<String> region) {
        return ResponseEntity.ok(orisEventImportQuery.listImportableEvents(region));
    }
}
