/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.xxd.processor.supplier.baijiu.ui.shell;

import org.eclipse.swt.SWT;
import org.eclipse.swt.events.PaintEvent;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Composite;

import net.openchrom.xxd.processor.supplier.baijiu.core.WorkingCurve;

/**
 * Concentration on the horizontal axis, response on the vertical axis.
 * Archived points are crosses. The fitted curve is a line.
 */
final class WorkingCurveCanvas extends Canvas {

	private WorkingCurve curve;
	private double[] concentration = new double[0];
	private double[] response = new double[0];

	WorkingCurveCanvas(Composite parent) {

		super(parent, SWT.DOUBLE_BUFFERED);
		GridData data = new GridData(SWT.FILL, SWT.FILL, true, true);
		data.heightHint = 160;
		data.minimumHeight = 120;
		data.widthHint = 280;
		setLayoutData(data);
		setBackground(getDisplay().getSystemColor(SWT.COLOR_WHITE));
		addPaintListener(this::paintCurve);
	}

	void show(WorkingCurve curve, double[] concentration, double[] response) {

		this.curve = curve;
		this.concentration = concentration == null ? new double[0] : concentration.clone();
		this.response = response == null ? new double[0] : response.clone();
		if(!isDisposed()) {
			redraw();
		}
	}

	private void paintCurve(PaintEvent event) {

		GC gc = event.gc;
		int width = getSize().x;
		int height = getSize().y;
		int left = 36;
		int right = Math.max(left + 8, width - 8);
		int top = 8;
		int bottom = Math.max(top + 8, height - 22);
		gc.setForeground(getDisplay().getSystemColor(SWT.COLOR_DARK_GRAY));
		gc.drawLine(left, top, left, bottom);
		gc.drawLine(left, bottom, right, bottom);
		if(curve == null || !curve.isValid() || concentration.length == 0) {
			return;
		}
		double minX = 0.0d;
		double maxX = 0.0d;
		double maxY = 0.0d;
		for(int i = 0; i < concentration.length; i++) {
			maxX = Math.max(maxX, concentration[i]);
			if(Double.isFinite(response[i])) {
				maxY = Math.max(maxY, response[i]);
			}
		}
		if(!(maxX > 0.0d)) {
			maxX = 1.0d;
		}
		for(int step = 0; step <= 40; step++) {
			double y = curve.responseAt(maxX * step / 40.0d);
			if(Double.isFinite(y)) {
				maxY = Math.max(maxY, y);
			}
		}
		if(!(maxY > 0.0d)) {
			maxY = 1.0d;
		}
		gc.setForeground(getDisplay().getSystemColor(SWT.COLOR_BLUE));
		int previousX = -1;
		int previousY = -1;
		for(int step = 0; step <= 40; step++) {
			double x = maxX * step / 40.0d;
			double y = curve.responseAt(x);
			if(!Double.isFinite(y)) {
				previousX = -1;
				continue;
			}
			int px = left + (int)Math.round((right - left) * (x - minX) / maxX);
			int py = bottom - (int)Math.round((bottom - top) * Math.max(0.0d, y) / maxY);
			if(previousX >= 0) {
				gc.drawLine(previousX, previousY, px, py);
			}
			previousX = px;
			previousY = py;
		}
		gc.setForeground(getDisplay().getSystemColor(SWT.COLOR_BLACK));
		for(int i = 0; i < concentration.length && i < response.length; i++) {
			if(!Double.isFinite(concentration[i]) || !Double.isFinite(response[i])) {
				continue;
			}
			int px = left + (int)Math.round((right - left) * concentration[i] / maxX);
			int py = bottom - (int)Math.round((bottom - top) * Math.max(0.0d, response[i]) / maxY);
			gc.drawLine(px - 3, py - 3, px + 3, py + 3);
			gc.drawLine(px - 3, py + 3, px + 3, py - 3);
		}
	}
}
