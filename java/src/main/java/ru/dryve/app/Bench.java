package ru.dryve.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.FuelCar;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Vehicle;
import ru.dryve.domain.VehicleStatus;
import ru.dryve.fleet.NearestNeighborPlanner;
import ru.dryve.fleet.TwoOptPlanner;
import ru.dryve.geo.Polygon;
import ru.dryve.search.SearchCriteria;
import ru.dryve.search.VehicleSearch;

/** Замеры времени (аналог python/bench.py): mvn -q compile && java -cp target/classes ru.dryve.app.Bench */
public final class Bench {

    private Bench() { }

    private static double best(Supplier<?> task, int repeat) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < repeat; i++) {
            long t = System.nanoTime();
            task.get();
            best = Math.min(best, (System.nanoTime() - t) / 1e6);
        }
        return best;
    }

    public static void main(String[] args) {
        Random rnd = new Random(42);
        CarClass[] classes = {CarClass.ECONOMY, CarClass.COMFORT, CarClass.PREMIUM};
        GeoPoint center = new GeoPoint(55.75, 37.62);
        System.out.println("algorithm,n,ms");
        for (int n : new int[] {1_000, 10_000, 50_000, 100_000}) {
            List<Vehicle> cars = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                cars.add(new FuelCar(i, "P" + i, "m", classes[rnd.nextInt(3)],
                        new GeoPoint(55.75 + (rnd.nextDouble() - 0.5) * 0.3, 37.62 + (rnd.nextDouble() - 0.5) * 0.5),
                        rnd.nextDouble() < 0.8 ? VehicleStatus.AVAILABLE : VehicleStatus.IN_TRIP, 5 + rnd.nextInt(96), 50));
            }
            VehicleSearch search = new VehicleSearch();
            SearchCriteria criteria = SearchCriteria.near(center).withRadius(5).withLimit(10);
            for (int w = 0; w < 20; w++) {
                search.findNearest(cars, criteria); // прогрев JIT
            }
            System.out.printf("find_nearest_cars,%d,%.2f%n", n, best(() -> search.findNearest(cars, criteria), 5));
        }
        for (int v : new int[] {10, 100, 1_000, 10_000}) {
            List<GeoPoint> pts = new ArrayList<>();
            for (int i = 0; i < v; i++) {
                pts.add(new GeoPoint(55.75 + 0.1 * rnd.nextDouble(), 37.6 + 0.1 * rnd.nextDouble()));
            }
            Polygon poly = new Polygon(pts);
            GeoPoint p = new GeoPoint(55.8, 37.65);
            for (int w = 0; w < 200; w++) {
                poly.contains(p);
            }
            System.out.printf("point_in_polygon,%d,%.4f%n", v, best(() -> poly.contains(p), 50));
        }
        for (int n : new int[] {10, 20, 40, 80}) {
            List<Vehicle> stops = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                stops.add(new FuelCar(i, "S" + i, "m", CarClass.ECONOMY,
                        new GeoPoint(55.75 + (rnd.nextDouble() - 0.5) * 0.2, 37.62 + (rnd.nextDouble() - 0.5) * 0.4),
                        VehicleStatus.AVAILABLE, 10, 50));
            }
            NearestNeighborPlanner nn = new NearestNeighborPlanner();
            TwoOptPlanner opt = new TwoOptPlanner(nn);
            for (int w = 0; w < 10; w++) {
                opt.plan(center, stops);
            }
            System.out.printf("nearest_neighbor_route,%d,%.2f%n", n, best(() -> nn.plan(center, stops), 5));
            System.out.printf("two_opt,%d,%.2f%n", n, best(() -> opt.plan(center, stops), 3));
        }
    }
}
