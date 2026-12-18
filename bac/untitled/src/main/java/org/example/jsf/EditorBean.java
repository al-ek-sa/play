package org.example.jsf;

import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;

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