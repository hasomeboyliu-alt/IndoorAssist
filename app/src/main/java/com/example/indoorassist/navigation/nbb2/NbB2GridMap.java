package com.example.indoorassist.navigation.nbb2;

/** 10 cm grid built solely from the confirmed black/gray/white raster. */
public final class NbB2GridMap {
    public static final int SOURCE_WIDTH = 3696;
    public static final int SOURCE_HEIGHT = 700;
    public static final int PIXELS_PER_CELL = 4;
    public static final double RESOLUTION_M = 0.10d;
    public static final double X0_M = 0d;
    public static final double Y0_M = -3.35d;
    public static final double CLEARANCE_M = 0.30d;
    public final int rows, columns;
    private final boolean[][] rawWalkable;
    private final boolean[][] walkable;
    private final boolean[][] avoid;

    private NbB2GridMap(boolean[][] rawWalkable, boolean[][] avoid, boolean[][] walkable) {
        this.rows = rawWalkable.length; this.columns = rawWalkable[0].length;
        this.rawWalkable = rawWalkable; this.avoid = avoid; this.walkable = walkable;
    }

    public static NbB2GridMap fromLuminance(int width, int height, int[] luminance) {
        if (width != SOURCE_WIDTH || height != SOURCE_HEIGHT) {
            throw new IllegalArgumentException("格網圖片尺寸必須是 3696×700，目前是 " + width + "×" + height);
        }
        int rows = height / PIXELS_PER_CELL, columns = width / PIXELS_PER_CELL;
        boolean[][] raw = new boolean[rows][columns];
        boolean[][] avoid = new boolean[rows][columns];
        for (int row = 0; row < rows; row++) for (int column = 0; column < columns; column++) {
            int sum = 0;
            for (int dy = 0; dy < PIXELS_PER_CELL; dy++) for (int dx = 0; dx < PIXELS_PER_CELL; dx++) {
                sum += luminance[(row * PIXELS_PER_CELL + dy) * width + column * PIXELS_PER_CELL + dx];
            }
            double brightness = sum / (255d * PIXELS_PER_CELL * PIXELS_PER_CELL);
            raw[row][column] = brightness >= 0.25d;
            avoid[row][column] = brightness >= 0.25d && brightness < 0.75d;
        }
        return new NbB2GridMap(raw, avoid, inflate(raw));
    }

    private static boolean[][] inflate(boolean[][] raw) {
        int rows = raw.length, columns = raw[0].length;
        int radius = (int) Math.ceil(CLEARANCE_M / RESOLUTION_M);
        boolean[][] result = new boolean[rows][columns];
        for (int row = 0; row < rows; row++) for (int column = 0; column < columns; column++) {
            if (!raw[row][column]) { result[row][column] = false; continue; }
            boolean clear = true;
            for (int dr = -radius; dr <= radius && clear; dr++) for (int dc = -radius; dc <= radius; dc++) {
                if (dr * dr + dc * dc > radius * radius) continue;
                int rr = row + dr, cc = column + dc;
                if (rr < 0 || rr >= rows || cc < 0 || cc >= columns || !raw[rr][cc]) { clear = false; break; }
            }
            result[row][column] = clear;
        }
        return result;
    }

    public Cell toCell(double x, double y) { return new Cell((int) ((y - Y0_M) / RESOLUTION_M), (int) ((x - X0_M) / RESOLUTION_M)); }
    public Point toPoint(Cell cell) { return new Point(X0_M + (cell.column + .5d) * RESOLUTION_M, Y0_M + (cell.row + .5d) * RESOLUTION_M); }
    public boolean inBounds(Cell cell) { return cell.row >= 0 && cell.row < rows && cell.column >= 0 && cell.column < columns; }
    public boolean isWalkable(Cell cell) { return inBounds(cell) && walkable[cell.row][cell.column]; }
    public boolean isAvoid(Cell cell) { return inBounds(cell) && avoid[cell.row][cell.column]; }
    public boolean isRawObstacle(double x, double y) { Cell c = toCell(x, y); return !inBounds(c) || !rawWalkable[c.row][c.column]; }

    public Cell nearestWalkable(Cell input) {
        if (isWalkable(input)) return input;
        Cell best = null; int bestDistance = Integer.MAX_VALUE;
        for (int row = 0; row < rows; row++) for (int column = 0; column < columns; column++) {
            if (!walkable[row][column]) continue;
            int distance = (row - input.row) * (row - input.row) + (column - input.column) * (column - input.column);
            if (distance < bestDistance) { bestDistance = distance; best = new Cell(row, column); }
        }
        return best;
    }

    public static final class Cell {
        public final int row, column;
        public Cell(int row, int column) { this.row = row; this.column = column; }
        @Override public boolean equals(Object value) { if (!(value instanceof Cell)) return false; Cell other = (Cell) value; return row == other.row && column == other.column; }
        @Override public int hashCode() { return 31 * row + column; }
    }
    public static final class Point { public final double x, y; public Point(double x, double y) { this.x = x; this.y = y; } }
}
