package minidraw.shape;

/**
 * 三维空间中的归一化坐标点 {@code (nx, ny, nz)}，范围通常在 {@code [-1, 1]^3} 内。
 *
 * <p>不可变值对象，用于存储三维空间画笔的真实三维轨迹点。</p>
 */
public final class Point3D {

    private final double nx;
    private final double ny;
    private final double nz;
    private final double camDepthHint;

    public Point3D(double nx, double ny, double nz) {
        this(nx, ny, nz, 0.0);
    }

    public Point3D(double nx, double ny, double nz, double camDepthHint) {
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.camDepthHint = camDepthHint;
    }

    public double getNx() {
        return nx;
    }

    public double getNy() {
        return ny;
    }

    public double getNz() {
        return nz;
    }

    public double getCamDepthHint() {
        return camDepthHint;
    }

    public double distanceTo(Point3D other) {
        if (other == null) {
            return Double.POSITIVE_INFINITY;
        }
        double dx = nx - other.nx;
        double dy = ny - other.ny;
        double dz = nz - other.nz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    @Override
    public String toString() {
        return String.format("(%.2f, %.2f, %.2f)", nx, ny, nz);
    }
}
