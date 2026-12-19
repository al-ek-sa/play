package org.example.service.newService;

import org.example.dto.newDTO.ComparisonPointDTO;
import org.example.entity.AreaVersionEntity;
import org.example.figure.Area;
import org.example.figure.Figure;
import org.example.figure.Point;
import org.example.figure.QuarterCircle;
import org.example.figure.Rectangle;
import org.example.figure.Triangle;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class ComparisonSvgService {

    private static final int WIDTH = 600;

    private static final double LEFT = 55;
    private static final double TOP = 25;
    private static final double PLOT_SIZE = 520;

    private static final String GRID_COLOR = "#e5e7eb";
    private static final String AXIS_COLOR = "#4b5563";

    private static final String AREA_ONE_COLOR = "#16a34a";
    private static final String AREA_TWO_COLOR = "#dc2626";

    private static final String HIT_COLOR = "#15803d";
    private static final String MISS_COLOR = "#b91c1c";
    private static final String BECAME_HIT_COLOR = "#4ade80";
    private static final String BECAME_MISS_COLOR = "#f87171";

    public String createComparisonSvg(
            List<ComparisonPointDTO> points,
            AreaVersionEntity areaOne,
            AreaVersionEntity areaTwo,
            BigDecimal r
    ) {
        return render(points, areaOne, areaTwo, r, 0);
    }

    public String createAreaOneSvg(
            List<ComparisonPointDTO> points,
            AreaVersionEntity areaOne,
            AreaVersionEntity areaTwo,
            BigDecimal r
    ) {
        return render(points, areaOne, areaTwo, r, 1);
    }

    public String createAreaTwoSvg(
            List<ComparisonPointDTO> points,
            AreaVersionEntity areaOne,
            AreaVersionEntity areaTwo,
            BigDecimal r
    ) {
        return render(points, areaOne, areaTwo, r, 2);
    }

    private String render(
            List<ComparisonPointDTO> points,
            AreaVersionEntity areaOne,
            AreaVersionEntity areaTwo,
            BigDecimal r,
            int mode
    ) {
        List<ComparisonPointDTO> safePoints =
                points == null ? List.of() : points;

        Area geometryOne = Area.variant(
                r,
                areaOne.getOffsetX(),
                areaOne.getOffsetY(),
                areaOne.getRotation()
        );

        Area geometryTwo = Area.variant(
                r,
                areaTwo.getOffsetX(),
                areaTwo.getOffsetY(),
                areaTwo.getRotation()
        );

        List<ShapePath> shapesOne = createPaths(
                geometryOne,
                areaOne.getRotation()
        );

        List<ShapePath> shapesTwo = createPaths(
                geometryTwo,
                areaTwo.getRotation()
        );

        Bounds bounds = new Bounds();

        for (ComparisonPointDTO point : safePoints) {
            bounds.include(
                    point.point().x().doubleValue(),
                    point.point().y().doubleValue()
            );
        }

        if (mode == 0 || mode == 1) {
            includeShapes(bounds, shapesOne);
        }

        if (mode == 0 || mode == 2) {
            includeShapes(bounds, shapesTwo);
        }

        bounds.prepare();

        StringBuilder svg = new StringBuilder(30000);

        svg.append("""
                <svg xmlns="http://www.w3.org/2000/svg"
                     viewBox="0 0 600 600"
                     width="600"
                     height="600"
                     preserveAspectRatio="xMidYMid meet"
                     role="img"
                     aria-label="Координатная плоскость с результатами сравнения">
                """);

        svg.append("""
                <rect x="0" y="0"
                      width="600"
                      height="600"
                      rx="12"
                      fill="#ffffff"/>
                """);

        appendGrid(svg, bounds);

        if (mode == 0 || mode == 1) {
            appendShapes(svg, shapesOne, bounds, AREA_ONE_COLOR);
        }

        if (mode == 0 || mode == 2) {
            appendShapes(svg, shapesTwo, bounds, AREA_TWO_COLOR);
        }

        appendAxes(svg, bounds);
        appendPoints(svg, safePoints, bounds, mode);
        appendVersionLabel(svg, areaOne, areaTwo, mode);

        svg.append("</svg>");

        return svg.toString();
    }

    private List<ShapePath> createPaths(
            Area area,
            BigDecimal rotation
    ) {
        List<ShapePath> paths = new ArrayList<>();

        for (Figure figure : area.figures()) {
            if (figure instanceof Rectangle rectangle) {
                paths.add(new ShapePath(List.of(
                        Coordinate.from(rectangle.a()),
                        Coordinate.from(rectangle.b()),
                        Coordinate.from(rectangle.c()),
                        Coordinate.from(rectangle.d())
                )));
            } else if (figure instanceof Triangle triangle) {
                paths.add(new ShapePath(List.of(
                        Coordinate.from(triangle.a()),
                        Coordinate.from(triangle.b()),
                        Coordinate.from(triangle.c())
                )));
            } else if (figure instanceof QuarterCircle circle) {
                paths.add(createQuarterCirclePath(circle, rotation));
            }
        }

        return paths;
    }

    private ShapePath createQuarterCirclePath(
            QuarterCircle circle,
            BigDecimal rotation
    ) {
        List<Coordinate> coordinates = new ArrayList<>();

        double centerX = circle.center().x().doubleValue();
        double centerY = circle.center().y().doubleValue();
        double radius = circle.radius().doubleValue();

        int startAngle = rotation.intValue();

        coordinates.add(new Coordinate(centerX, centerY));

        for (int i = 0; i <= 64; i++) {
            double angle = Math.toRadians(startAngle + 90.0 * i / 64);

            double x = centerX + radius * Math.cos(angle);
            double y = centerY + radius * Math.sin(angle);

            coordinates.add(new Coordinate(x, y));
        }

        return new ShapePath(coordinates);
    }

    private void includeShapes(
            Bounds bounds,
            List<ShapePath> shapes
    ) {
        for (ShapePath shape : shapes) {
            for (Coordinate point : shape.coordinates()) {
                bounds.include(point.x(), point.y());
            }
        }
    }

    private void appendGrid(
            StringBuilder svg,
            Bounds bounds
    ) {
        double step = niceStep(bounds.size);

        double startX = Math.ceil(bounds.minX / step) * step;
        double startY = Math.ceil(bounds.minY / step) * step;

        for (double x = startX; x <= bounds.maxX; x += step) {
            double sx = bounds.toX(x);

            svg.append("<line x1=\"").append(f(sx))
                    .append("\" y1=\"").append(f(TOP))
                    .append("\" x2=\"").append(f(sx))
                    .append("\" y2=\"").append(f(TOP + PLOT_SIZE))
                    .append("\" stroke=\"").append(GRID_COLOR)
                    .append("\" stroke-width=\"1\"/>");

            if (Math.abs(x) > 0.00001) {
                svg.append("<text x=\"").append(f(sx))
                        .append("\" y=\"").append(f(TOP + PLOT_SIZE + 20))
                        .append("\" text-anchor=\"middle\"")
                        .append(" font-size=\"11\" fill=\"#737b8c\">")
                        .append(f(x))
                        .append("</text>");
            }
        }

        for (double y = startY; y <= bounds.maxY; y += step) {
            double sy = bounds.toY(y);

            svg.append("<line x1=\"").append(f(LEFT))
                    .append("\" y1=\"").append(f(sy))
                    .append("\" x2=\"").append(f(LEFT + PLOT_SIZE))
                    .append("\" y2=\"").append(f(sy))
                    .append("\" stroke=\"").append(GRID_COLOR)
                    .append("\" stroke-width=\"1\"/>");

            if (Math.abs(y) > 0.00001) {
                svg.append("<text x=\"").append(f(LEFT - 12))
                        .append("\" y=\"").append(f(sy + 4))
                        .append("\" text-anchor=\"end\"")
                        .append(" font-size=\"11\" fill=\"#737b8c\">")
                        .append(f(y))
                        .append("</text>");
            }
        }
    }

    private void appendAxes(
            StringBuilder svg,
            Bounds bounds
    ) {
        if (bounds.minY <= 0 && bounds.maxY >= 0) {
            double y = bounds.toY(0);

            svg.append("<line x1=\"").append(f(LEFT))
                    .append("\" y1=\"").append(f(y))
                    .append("\" x2=\"").append(f(LEFT + PLOT_SIZE))
                    .append("\" y2=\"").append(f(y))
                    .append("\" stroke=\"").append(AXIS_COLOR)
                    .append("\" stroke-width=\"1.7\"/>");
        }

        if (bounds.minX <= 0 && bounds.maxX >= 0) {
            double x = bounds.toX(0);

            svg.append("<line x1=\"").append(f(x))
                    .append("\" y1=\"").append(f(TOP))
                    .append("\" x2=\"").append(f(x))
                    .append("\" y2=\"").append(f(TOP + PLOT_SIZE))
                    .append("\" stroke=\"").append(AXIS_COLOR)
                    .append("\" stroke-width=\"1.7\"/>");
        }

        svg.append("<text x=\"").append(f(LEFT + PLOT_SIZE - 5))
                .append("\" y=\"").append(f(TOP + PLOT_SIZE + 37))
                .append("\" fill=\"#374151\"")
                .append(" font-size=\"13\" font-weight=\"700\">X</text>");

        svg.append("<text x=\"").append(f(LEFT - 28))
                .append("\" y=\"").append(f(TOP + 8))
                .append("\" fill=\"#374151\"")
                .append(" font-size=\"13\" font-weight=\"700\">Y</text>");
    }

    private void appendShapes(
            StringBuilder svg,
            List<ShapePath> shapes,
            Bounds bounds,
            String color
    ) {
        for (ShapePath shape : shapes) {
            List<Coordinate> coordinates = shape.coordinates();

            if (coordinates.isEmpty()) {
                continue;
            }

            Coordinate first = coordinates.get(0);

            svg.append("<path d=\"M ")
                    .append(f(bounds.toX(first.x())))
                    .append(" ")
                    .append(f(bounds.toY(first.y())));

            for (int i = 1; i < coordinates.size(); i++) {
                Coordinate point = coordinates.get(i);

                svg.append(" L ")
                        .append(f(bounds.toX(point.x())))
                        .append(" ")
                        .append(f(bounds.toY(point.y())));
            }

            svg.append(" Z\"")
                    .append(" fill=\"").append(color).append("\"")
                    .append(" fill-opacity=\"0.17\"")
                    .append(" stroke=\"").append(color).append("\"")
                    .append(" stroke-width=\"2\"")
                    .append(" stroke-linejoin=\"round\"")
                    .append("/>");
        }
    }

    private void appendPoints(
            StringBuilder svg,
            List<ComparisonPointDTO> points,
            Bounds bounds,
            int mode
    ) {
        for (int i = 0; i < points.size(); i++) {
            ComparisonPointDTO point = points.get(i);

            double x = point.point().x().doubleValue();
            double y = point.point().y().doubleValue();

            String color;

            if (mode == 0) {
                color = switch (point.type()) {
                    case "BOTH_HIT" -> HIT_COLOR;
                    case "BOTH_MISS" -> MISS_COLOR;
                    case "BECAME_HIT" -> BECAME_HIT_COLOR;
                    case "BECAME_MISS" -> BECAME_MISS_COLOR;
                    default -> "#737b8c";
                };
            } else {
                boolean hit = mode == 1
                        ? point.resultOne()
                        : point.resultTwo();

                color = hit ? HIT_COLOR : MISS_COLOR;
            }

            svg.append("<circle")
                    .append(" class=\"comparison-svg-point\"")
                    .append(" data-point-index=\"").append(i).append("\"")
                    .append(" data-x=\"").append(f(x)).append("\"")
                    .append(" data-y=\"").append(f(y)).append("\"")
                    .append(" cx=\"").append(f(bounds.toX(x))).append("\"")
                    .append(" cy=\"").append(f(bounds.toY(y))).append("\"")
                    .append(" r=\"4.2\"")
                    .append(" fill=\"").append(color).append("\"")
                    .append(" stroke=\"#ffffff\"")
                    .append(" stroke-width=\"1.2\">");

            svg.append("<title>")
                    .append("X: ").append(f(x))
                    .append(", Y: ").append(f(y))
                    .append("</title>");

            svg.append("</circle>");
        }
    }

    private void appendVersionLabel(
            StringBuilder svg,
            AreaVersionEntity areaOne,
            AreaVersionEntity areaTwo,
            int mode
    ) {
        String label;

        if (mode == 0) {
            label = "A: " + areaOne.getVersion()
                    + " | B: " + areaTwo.getVersion();
        } else if (mode == 1) {
            label = "Версия A: " + areaOne.getVersion();
        } else {
            label = "Версия B: " + areaTwo.getVersion();
        }

        svg.append("<text x=\"").append(WIDTH - 18)
                .append("\" y=\"20\"")
                .append(" text-anchor=\"end\"")
                .append(" font-size=\"12\"")
                .append(" font-weight=\"700\"")
                .append(" fill=\"#6b7280\">")
                .append(label)
                .append("</text>");
    }

    private double niceStep(double size) {
        double raw = size / 8.0;
        double power = Math.pow(10, Math.floor(Math.log10(raw)));
        double normalized = raw / power;

        if (normalized <= 1) {
            return power;
        }

        if (normalized <= 2) {
            return 2 * power;
        }

        if (normalized <= 5) {
            return 5 * power;
        }

        return 10 * power;
    }

    private String f(double value) {
        if (Math.abs(value) < 0.000001) {
            value = 0;
        }

        return String.format(Locale.US, "%.3f", value)
                .replaceAll("0+$", "")
                .replaceAll("\\.$", "");
    }

    private record Coordinate(double x, double y) {

        private static Coordinate from(Point point) {
            return new Coordinate(
                    point.x().doubleValue(),
                    point.y().doubleValue()
            );
        }
    }

    private record ShapePath(List<Coordinate> coordinates) {
    }

    private static class Bounds {

        private double minX = Double.POSITIVE_INFINITY;
        private double maxX = Double.NEGATIVE_INFINITY;

        private double minY = Double.POSITIVE_INFINITY;
        private double maxY = Double.NEGATIVE_INFINITY;

        private double size;

        void include(double x, double y) {
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);

            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }

        void prepare() {
            if (!Double.isFinite(minX)) {
                minX = -5;
                maxX = 5;
                minY = -5;
                maxY = 5;
            }

            double centerX = (minX + maxX) / 2;
            double centerY = (minY + maxY) / 2;

            double rangeX = maxX - minX;
            double rangeY = maxY - minY;

            size = Math.max(rangeX, rangeY);

            if (size < 1) {
                size = 10;
            }

            size *= 1.22;

            minX = centerX - size / 2;
            maxX = centerX + size / 2;

            minY = centerY - size / 2;
            maxY = centerY + size / 2;
        }

        double toX(double x) {
            return LEFT + (x - minX) / size * PLOT_SIZE;
        }

        double toY(double y) {
            return TOP + (maxY - y) / size * PLOT_SIZE;
        }
    }
}