package ru.dryve.geo;

import java.util.List;
import ru.dryve.domain.GeoPoint;

/** Многоугольник на карте. */
public final class Polygon {

    private static final double EPS = 1e-12;
    private final List<GeoPoint> vertices;

    public Polygon(List<GeoPoint> vertices) {
        if (vertices.size() < 3) {
            throw new IllegalArgumentException("многоугольник должен содержать не менее трёх вершин");
        }
        this.vertices = List.copyOf(vertices);
    }

    /** Трассировка луча; точки на границе считаются внутренними. O(V). */
    public boolean contains(GeoPoint p) {
        boolean inside = false;
        int n = vertices.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            GeoPoint a = vertices.get(i);
            GeoPoint b = vertices.get(j);
            if (onSegment(p, a, b)) {
                return true;
            }
            if ((a.lat() > p.lat()) != (b.lat() > p.lat())) {
                double xCross = (b.lon() - a.lon()) * (p.lat() - a.lat()) / (b.lat() - a.lat()) + a.lon();
                if (p.lon() < xCross) {
                    inside = !inside;
                }
            }
        }
        return inside;
    }

    private static boolean onSegment(GeoPoint p, GeoPoint a, GeoPoint b) {
        double cross = (b.lon() - a.lon()) * (p.lat() - a.lat()) - (b.lat() - a.lat()) * (p.lon() - a.lon());
        return Math.abs(cross) <= EPS
                && p.lon() >= Math.min(a.lon(), b.lon()) - EPS && p.lon() <= Math.max(a.lon(), b.lon()) + EPS
                && p.lat() >= Math.min(a.lat(), b.lat()) - EPS && p.lat() <= Math.max(a.lat(), b.lat()) + EPS;
    }

    public List<GeoPoint> vertices() {
        return vertices;
    }
}
