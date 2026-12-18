package org.example.service.newService;

import org.example.dto.newDTO.ComparisonPointDTO;
import org.example.dto.newDTO.PointDTO;
import org.example.entity.AreaVersionEntity;
import org.example.figure.Area;
import org.example.figure.Point;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
public class ResultPointsService {

    private static final List<BigDecimal> X_VALUES = List.of(
            new BigDecimal("-2"),
            new BigDecimal("-1.5"),
            new BigDecimal("-1"),
            new BigDecimal("-0.5"),
            BigDecimal.ZERO,
            new BigDecimal("0.5"),
            BigDecimal.ONE,
            new BigDecimal("1.5"),
            new BigDecimal("2")
    );

    private static final BigDecimal Y_MIN = new BigDecimal("-3");
    private static final BigDecimal Y_STEP = new BigDecimal("0.4");
    private static final int Y_COUNT = 21;

    public List<ComparisonPointDTO> comparisonPoint(
            AreaVersionEntity versionOne,
            AreaVersionEntity versionTWo,
            BigDecimal r
    ) {
        Area areaOne = Area.variant(r, versionOne.getOffsetX(), versionOne.getOffsetY(), versionOne.getRotation());
        Area areaTwo = Area.variant(r, versionTWo.getOffsetX(), versionTWo.getOffsetY(), versionTWo.getRotation());

        List<ComparisonPointDTO> result = new ArrayList<>();

        List<BigDecimal> yValues = generateY();

        for (BigDecimal x: X_VALUES) {
            for (BigDecimal y: yValues) {
                Point point = new Point(x, y);

                boolean resultOne = areaOne.contains(point);
                boolean resultTwo = areaTwo.contains(point);

                String type = determineType(resultOne, resultTwo);

                PointDTO pointDTO = new PointDTO(x, y);

                result.add(new ComparisonPointDTO(
                        pointDTO,
                        resultOne,
                        resultTwo,
                        type
                ));
            }
        }
        return result;
    }

    private List<BigDecimal> generateY() {
        List<BigDecimal> values = new ArrayList<>(Y_COUNT);

        for (int i = 0; i < Y_COUNT; i++) {
            BigDecimal y = Y_MIN.add(
                    Y_STEP.multiply(BigDecimal.valueOf(i))
            );

            values.add(y);
        }

        return values;
    }

    private String determineType(boolean resultOne, boolean resultTwo) {

        if (resultOne && resultTwo) {
            return "BOTH_HIT";
        }

        if (!resultOne && !resultTwo) {
            return "BOTH_MISS";
        }

        if (!resultOne) {
            return "BECAME_HIT";
        }

        return "BECAME_MISS";
    }
}
