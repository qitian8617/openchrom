/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.rcp.compilation.baijiu.ui.parts;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Composite;

/**
 * Empty plot frame: axes, ticks, titles, and a light grid. No series
 * and no data file.
 */
final class BaijiuEmptyChromatogramCanvas extends Canvas {

	private final int runMinutes;

	BaijiuEmptyChromatogramCanvas(Composite parent, int runMinutes) {

		super(parent, SWT.DOUBLE_BUFFERED);
		this.runMinutes = Math.max(1, runMinutes);
		setBackground(getDisplay().getSystemColor(SWT.COLOR_WHITE));
		addPaintListener(event -> paintFrame(event.gc));
	}

	private void paintFrame(GC gc) {

		Point size = getSize();
		if(size.x < 80 || size.y < 80) {
			return;
		}
		Color grid = new Color(getDisplay(), 220, 226, 232);
		Color ink = new Color(getDisplay(), 36, 72, 97);
		Color axis = new Color(getDisplay(), 90, 104, 116);
		try {
			int left = 64;
			int right = size.x - 28;
			int top = 28;
			int bottom = size.y - 42;
			if(right <= left || bottom <= top) {
				return;
			}
			gc.setBackground(getDisplay().getSystemColor(SWT.COLOR_WHITE));
			gc.fillRectangle(0, 0, size.x, size.y);
			gc.setForeground(grid);
			int xTicks = Math.min(runMinutes, 10);
			for(int i = 0; i <= xTicks; i++) {
				int x = left + (right - left) * i / xTicks;
				gc.drawLine(x, top, x, bottom);
			}
			for(int i = 0; i <= 5; i++) {
				int y = bottom - (bottom - top) * i / 5;
				gc.drawLine(left, y, right, y);
			}
			gc.setForeground(axis);
			gc.setLineWidth(1);
			gc.drawLine(left, top, left, bottom);
			gc.drawLine(left, bottom, right, bottom);
			gc.setForeground(ink);
			for(int i = 0; i <= xTicks; i++) {
				int minute = runMinutes * i / xTicks;
				String label = Integer.toString(minute);
				int x = left + (right - left) * i / xTicks;
				Point extent = gc.stringExtent(label);
				gc.drawString(label, x - extent.x / 2, bottom + 4, true);
			}
			for(int i = 0; i <= 5; i++) {
				int value = (int)Math.round(BaijiuEmptyChromatogramFrame.Y_MAX * i / 5d);
				String label = Integer.toString(value);
				int y = bottom - (bottom - top) * i / 5;
				Point extent = gc.stringExtent(label);
				gc.drawString(label, left - extent.x - 6, y - extent.y / 2, true);
			}
			Point xTitle = gc.stringExtent(BaijiuEmptyChromatogramFrame.X_TITLE);
			gc.drawString(BaijiuEmptyChromatogramFrame.X_TITLE, left + (right - left - xTitle.x) / 2, bottom + 20, true);
			gc.drawString(BaijiuEmptyChromatogramFrame.Y_TITLE, 8, 6, true);
		} finally {
			grid.dispose();
			ink.dispose();
			axis.dispose();
		}
	}
}
