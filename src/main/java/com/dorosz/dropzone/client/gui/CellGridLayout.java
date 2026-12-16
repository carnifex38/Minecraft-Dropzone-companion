package com.dorosz.dropzone.client.gui;

record CellGridLayout(int cellWidth, int cellHeight, int backgroundColor, int emptyMessagePadding) {
    int columns(int gridWidth) {
        return Math.max(1, gridWidth / this.cellWidth);
    }

    int maxScroll(int entryCount, int gridWidth, int gridHeight) {
        int columns = this.columns(gridWidth);
        int rows = (entryCount + columns - 1) / columns;
        return Math.max(0, rows * this.cellHeight - gridHeight);
    }

    double clampScroll(double scrollOffset, int entryCount, int gridWidth, int gridHeight) {
        return Math.max(0, Math.min(scrollOffset, this.maxScroll(entryCount, gridWidth, gridHeight)));
    }

    double scrolledByWheel(double scrollOffset, double wheelNotches, int entryCount, int gridWidth, int gridHeight) {
        return this.clampScroll(scrollOffset - wheelNotches * (this.cellHeight / 2.0), entryCount, gridWidth, gridHeight);
    }

    int cellLeft(int index, int gridWidth) {
        return index % this.columns(gridWidth) * this.cellWidth;
    }

    int cellTop(int index, int gridWidth, double scrollOffset) {
        return index / this.columns(gridWidth) * this.cellHeight - (int) scrollOffset;
    }

    boolean isOutsideViewport(int cellTop, int gridHeight) {
        return cellTop + this.cellHeight < 0 || cellTop > gridHeight;
    }
}
