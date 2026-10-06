package com.rushhour.model;

/** A slide direction in zero-based screen coordinates. */
public enum Direction {
    /** Decreasing row. */
    UP(Orientation.VERTICAL, -1, 0),
    /** Increasing row. */
    DOWN(Orientation.VERTICAL, 1, 0),
    /** Decreasing column. */
    LEFT(Orientation.HORIZONTAL, 0, -1),
    /** Increasing column. */
    RIGHT(Orientation.HORIZONTAL, 0, 1);

    /** Fixed axis compatible with this direction or boundary. */
    private final Orientation orientation;
    /** Signed row displacement for one cell of travel. */
    private final int rowDelta;
    /** Signed column displacement for one cell of travel. */
    private final int columnDelta;

    /**
     * Defines the direction's axis and unit displacement.
     * @param orientation allowed vehicle axis
     * @param rowDelta row displacement
     * @param columnDelta column displacement
     */
    Direction(Orientation orientation, int rowDelta, int columnDelta) {
        this.orientation = orientation;
        this.rowDelta = rowDelta;
        this.columnDelta = columnDelta;
    }

    /**
     * Returns the allowed vehicle axis.
     * @return the allowed vehicle axis
     */
    public Orientation orientation() { return orientation; }

    /**
     * Returns row displacement for one cell.
     * @return row displacement for one cell
     */
    public int rowDelta() { return rowDelta; }

    /**
     * Returns column displacement for one cell.
     * @return column displacement for one cell
     */
    public int columnDelta() { return columnDelta; }
}
