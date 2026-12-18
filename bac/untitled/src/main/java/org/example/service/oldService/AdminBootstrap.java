package org.example.service.oldService;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.inject.Inject;

@Singleton
@Startup
public class AdminBootstrap {

    @Inject
    private AdminBootstrapService bootstrapService;

    @PostConstruct
    public void initialize() {
        bootstrapService.createInitialAdmin();
    }
}
