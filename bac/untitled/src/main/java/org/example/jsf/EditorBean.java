package org.example.jsf;

import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.validation.constraints.NotNull;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.example.entity.AreaVersionEntity;
import org.example.service.HistoryAreaService;

import org.primefaces.model.LazyDataModel;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Named
@ViewScoped
@Getter
@Setter
@NoArgsConstructor
public class EditorBean implements Serializable {

    private BigDecimal offsetX = BigDecimal.ZERO;

    private BigDecimal offsetY = BigDecimal.ZERO;

    private BigDecimal rotation = BigDecimal.ZERO;
}