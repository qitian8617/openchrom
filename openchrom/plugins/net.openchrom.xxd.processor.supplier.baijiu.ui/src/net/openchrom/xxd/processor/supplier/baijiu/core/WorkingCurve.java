/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.xxd.processor.supplier.baijiu.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Working curve of response against known concentration.
 * <p>
 * {@code response = a + b·C + c·C²}. Order 1 leaves {@code c = 0}. Forcing
 * through the origin leaves {@code a = 0}. A single archived concentration
 * is always the through-origin line {@code response = b·C} with
 * {@code b = response / C}, so {@code C = response / b} matches single-point
 * external standard ({@code RF = C / response}, {@code C = RF × response}).
 * <p>
 * When through-origin is requested and a zero-concentration point exists, that
 * blank response is subtracted from the other points before the fit, and the
 * same blank is subtracted from a sample response before solving for C.
 * A negative solved concentration is reported as 0.
 * <p>
 * Parallel points that share a concentration are averaged before the fit.
 * The caller supplies the response: peak area, peak height, or, when an
 * internal standard is designated, {@code (analyte / ISTD) × ISTD amount}.
 */
public final class WorkingCurve {

	private final boolean valid;
	private final String message;
	private final int order;
	private final boolean throughOrigin;
	private final double a;
	private final double b;
	private final double c;
	private final double blankResponse;
	private final double rSquared;
	private final double calibrationMid;

	private WorkingCurve(boolean valid, String message, int order, boolean throughOrigin, double a, double b, double c, double blankResponse, double rSquared, double calibrationMid) {

		this.valid = valid;
		this.message = message == null ? "" : message;
		this.order = order;
		this.throughOrigin = throughOrigin;
		this.a = a;
		this.b = b;
		this.c = c;
		this.blankResponse = blankResponse;
		this.rSquared = rSquared;
		this.calibrationMid = calibrationMid;
	}

	public static WorkingCurve invalid(String message) {

		return new WorkingCurve(false, message, 1, false, Double.NaN, Double.NaN, 0.0d, Double.NaN, Double.NaN, Double.NaN);
	}

	public static WorkingCurve stored(int order, boolean throughOrigin, double a, double b, double c, double blankResponse, double rSquared) {

		boolean ok = (order == 1 || order == 2) && Double.isFinite(b) && Double.isFinite(a);
		return new WorkingCurve(ok, ok ? "" : "\u5de5\u4f5c\u66f2\u7ebf\u4e0d\u5b8c\u6574", order, throughOrigin, a, b, c, blankResponse, rSquared, Double.NaN);
	}

	public boolean isValid() {

		return valid;
	}

	public String getMessage() {

		return message;
	}

	public int getOrder() {

		return order;
	}

	public boolean isThroughOrigin() {

		return throughOrigin;
	}

	public double getA() {

		return a;
	}

	public double getB() {

		return b;
	}

	public double getC() {

		return c;
	}

	public double getBlankResponse() {

		return blankResponse;
	}

	public double getRSquared() {

		return rSquared;
	}

	/**
	 * Response predicted at {@code concentration}, after a blank was removed
	 * from the fit the prediction is the blank-corrected response.
	 */
	public double responseAt(double concentration) {

		if(!valid || !Double.isFinite(concentration)) {
			return Double.NaN;
		}
		return a + b * concentration + c * concentration * concentration;
	}

	/**
	 * @param response measured response, not yet blank-corrected
	 * @return concentration, or 0 when the solved value is negative
	 */
	public double concentrationOf(double response) {

		if(!valid || !Double.isFinite(response)) {
			return Double.NaN;
		}
		double y = response;
		if(Double.isFinite(blankResponse)) {
			y = response - blankResponse;
		}
		double solved = solve(y);
		if(!Double.isFinite(solved)) {
			return Double.NaN;
		}
		return solved < 0.0d ? 0.0d : solved;
	}

	public String equation() {

		if(!valid) {
			return message;
		}
		String origin = throughOrigin ? "\u8fc7\u96f6" : "\u542b\u622a\u8ddd";
		return String.format(Locale.US, "\u54cd\u5e94 = %.6g + %.6g\u00d7\u6d53\u5ea6 + %.6g\u00d7\u6d53\u5ea6\u00b2\uff08%d\u9636\uff0c%s\uff0cR\u00b2=%.4f\uff09", a, b, c, order, origin, rSquared);
	}

	public static WorkingCurve fit(double[] concentration, double[] response, int order, boolean throughOrigin) {

		if(concentration == null || response == null || concentration.length != response.length) {
			return invalid("\u6d53\u5ea6\u4e0e\u54cd\u5e94\u6570\u76ee\u4e0d\u4e00\u81f4\u3002");
		}
		int requested = order >= 2 ? 2 : 1;
		List<Double> xs = new ArrayList<>();
		List<Double> ys = new ArrayList<>();
		double blankSum = 0.0d;
		int blankCount = 0;
		for(int i = 0; i < concentration.length; i++) {
			double x = concentration[i];
			double y = response[i];
			if(!Double.isFinite(x) || !Double.isFinite(y) || x < 0.0d || y < 0.0d) {
				continue;
			}
			if(throughOrigin && x <= 1.0e-12d) {
				blankSum += y;
				blankCount++;
				continue;
			}
			xs.add(x);
			ys.add(y);
		}
		double blank = blankCount > 0 ? blankSum / blankCount : Double.NaN;
		if(Double.isFinite(blank)) {
			for(int i = 0; i < ys.size(); i++) {
				ys.set(i, ys.get(i) - blank);
			}
		}
		averageParallels(xs, ys);
		if(xs.isEmpty()) {
			return invalid("\u6ca1\u6709\u53ef\u7528\u4e8e\u5de5\u4f5c\u66f2\u7ebf\u7684\u6807\u51c6\u70b9\u3002");
		}
		double mid = 0.0d;
		for(double x : xs) {
			mid += x;
		}
		mid /= xs.size();
		if(xs.size() == 1) {
			double x = xs.get(0);
			double y = ys.get(0);
			if(!(x > 0.0d)) {
				return invalid("\u5355\u70b9\u5de5\u4f5c\u66f2\u7ebf\u9700\u8981\u5927\u4e8e 0 \u7684\u6807\u51c6\u6d53\u5ea6\u3002");
			}
			return finish(1, true, 0.0d, y / x, 0.0d, blank, xs, ys, mid);
		}
		if(requested == 2 && xs.size() < 3) {
			return invalid("\u629b\u7269\u7ebf\u81f3\u5c11\u9700\u8981 3 \u4e2a\u4e0d\u540c\u6d53\u5ea6\u3002");
		}
		if(requested == 1 && !throughOrigin && xs.size() < 2) {
			return invalid("\u76f4\u7ebf\u81f3\u5c11\u9700\u8981 2 \u4e2a\u6d53\u5ea6\u3002");
		}
		double[] x = new double[xs.size()];
		double[] y = new double[ys.size()];
		for(int i = 0; i < x.length; i++) {
			x[i] = xs.get(i);
			y[i] = ys.get(i);
		}
		if(requested == 1) {
			double[] line = throughOrigin ? lineThroughOrigin(x, y) : lineWithIntercept(x, y);
			if(line == null) {
				return invalid("\u76f4\u7ebf\u62df\u5408\u5931\u8d25\u3002");
			}
			return finish(1, throughOrigin, line[0], line[1], 0.0d, blank, xs, ys, mid);
		}
		double[] quad = throughOrigin ? quadraticThroughOrigin(x, y) : quadraticWithIntercept(x, y);
		if(quad == null) {
			return invalid("\u629b\u7269\u7ebf\u62df\u5408\u5931\u8d25\u3002");
		}
		return finish(2, throughOrigin, quad[0], quad[1], quad[2], blank, xs, ys, mid);
	}

	public String format() {

		return String.format(Locale.US, "%d;%d;%.12g;%.12g;%.12g;%s;%.12g", order, throughOrigin ? 1 : 0, a, b, c, Double.isFinite(blankResponse) ? String.format(Locale.US, "%.12g", blankResponse) : "", rSquared);
	}

	public static WorkingCurve parse(String text) {

		if(text == null || text.isBlank()) {
			return invalid("");
		}
		String[] part = text.split(";", -1);
		if(part.length < 7) {
			return invalid("");
		}
		try {
			int order = Integer.parseInt(part[0].trim());
			boolean origin = "1".equals(part[1].trim());
			double a = Double.parseDouble(part[2].trim());
			double b = Double.parseDouble(part[3].trim());
			double c = Double.parseDouble(part[4].trim());
			double blank = part[5].isBlank() ? Double.NaN : Double.parseDouble(part[5].trim());
			double r2 = Double.parseDouble(part[6].trim());
			return stored(order, origin, a, b, c, blank, r2);
		} catch(NumberFormatException e) {
			return invalid("");
		}
	}

	private double solve(double y) {

		if(order <= 1 || Math.abs(c) < 1.0e-15d) {
			if(Math.abs(b) < 1.0e-15d) {
				return Double.NaN;
			}
			return (y - a) / b;
		}
		double aa = c;
		double bb = b;
		double cc = a - y;
		double disc = bb * bb - 4.0d * aa * cc;
		if(disc < 0.0d) {
			if(disc > -1.0e-10d) {
				disc = 0.0d;
			} else {
				return Double.NaN;
			}
		}
		double root = Math.sqrt(disc);
		double x1 = (-bb + root) / (2.0d * aa);
		double x2 = (-bb - root) / (2.0d * aa);
		return prefer(x1, x2);
	}

	private double prefer(double x1, double x2) {

		boolean ok1 = Double.isFinite(x1);
		boolean ok2 = Double.isFinite(x2);
		if(!ok1 && !ok2) {
			return Double.NaN;
		}
		if(!ok1) {
			return x2;
		}
		if(!ok2) {
			return x1;
		}
		if(!Double.isFinite(calibrationMid)) {
			return Math.abs(x1) <= Math.abs(x2) ? x1 : x2;
		}
		return Math.abs(x1 - calibrationMid) <= Math.abs(x2 - calibrationMid) ? x1 : x2;
	}

	private static WorkingCurve finish(int order, boolean throughOrigin, double a, double b, double c, double blank, List<Double> xs, List<Double> ys, double mid) {

		if(!Double.isFinite(a) || !Double.isFinite(b) || !Double.isFinite(c)) {
			return invalid("\u5de5\u4f5c\u66f2\u7ebf\u7cfb\u6570\u65e0\u6548\u3002");
		}
		double ssRes = 0.0d;
		double mean = 0.0d;
		for(double y : ys) {
			mean += y;
		}
		mean /= ys.size();
		double ssTot = 0.0d;
		for(int i = 0; i < xs.size(); i++) {
			double predicted = a + b * xs.get(i) + c * xs.get(i) * xs.get(i);
			double delta = ys.get(i) - predicted;
			ssRes += delta * delta;
			double around = ys.get(i) - mean;
			ssTot += around * around;
		}
		double r2 = ssTot <= 1.0e-18d ? (ssRes <= 1.0e-18d ? 1.0d : 0.0d) : 1.0d - ssRes / ssTot;
		return new WorkingCurve(true, "", order, throughOrigin, a, b, c, blank, r2, mid);
	}

	private static void averageParallels(List<Double> xs, List<Double> ys) {

		int n = xs.size();
		if(n < 2) {
			return;
		}
		Integer[] index = new Integer[n];
		for(int i = 0; i < n; i++) {
			index[i] = i;
		}
		java.util.Arrays.sort(index, (left, right) -> Double.compare(xs.get(left), xs.get(right)));
		List<Double> ax = new ArrayList<>();
		List<Double> ay = new ArrayList<>();
		int cursor = 0;
		while(cursor < n) {
			double x = xs.get(index[cursor]);
			double sum = 0.0d;
			int count = 0;
			while(cursor < n && Math.abs(xs.get(index[cursor]) - x) <= 1.0e-9d * Math.max(1.0d, Math.abs(x))) {
				sum += ys.get(index[cursor]);
				count++;
				cursor++;
			}
			ax.add(x);
			ay.add(sum / count);
		}
		xs.clear();
		ys.clear();
		xs.addAll(ax);
		ys.addAll(ay);
	}

	private static double[] lineThroughOrigin(double[] x, double[] y) {

		double xx = 0.0d;
		double xy = 0.0d;
		for(int i = 0; i < x.length; i++) {
			xx += x[i] * x[i];
			xy += x[i] * y[i];
		}
		if(!(xx > 0.0d)) {
			return null;
		}
		return new double[]{0.0d, xy / xx};
	}

	private static double[] lineWithIntercept(double[] x, double[] y) {

		int n = x.length;
		double sx = 0.0d;
		double sy = 0.0d;
		double sxx = 0.0d;
		double sxy = 0.0d;
		for(int i = 0; i < n; i++) {
			sx += x[i];
			sy += y[i];
			sxx += x[i] * x[i];
			sxy += x[i] * y[i];
		}
		double den = n * sxx - sx * sx;
		if(Math.abs(den) < 1.0e-18d) {
			return null;
		}
		double slope = (n * sxy - sx * sy) / den;
		double intercept = (sy - slope * sx) / n;
		return new double[]{intercept, slope};
	}

	private static double[] quadraticThroughOrigin(double[] x, double[] y) {

		double s2 = 0.0d;
		double s3 = 0.0d;
		double s4 = 0.0d;
		double sxy = 0.0d;
		double sx2y = 0.0d;
		for(int i = 0; i < x.length; i++) {
			double x2 = x[i] * x[i];
			double x3 = x2 * x[i];
			s2 += x2;
			s3 += x3;
			s4 += x2 * x2;
			sxy += x[i] * y[i];
			sx2y += x2 * y[i];
		}
		double[] solved = solve2(s2, s3, sxy, s3, s4, sx2y);
		if(solved == null) {
			return null;
		}
		return new double[]{0.0d, solved[0], solved[1]};
	}

	private static double[] quadraticWithIntercept(double[] x, double[] y) {

		int n = x.length;
		double s1 = 0.0d;
		double s2 = 0.0d;
		double s3 = 0.0d;
		double s4 = 0.0d;
		double sy = 0.0d;
		double sxy = 0.0d;
		double sx2y = 0.0d;
		for(int i = 0; i < n; i++) {
			double x2 = x[i] * x[i];
			s1 += x[i];
			s2 += x2;
			s3 += x2 * x[i];
			s4 += x2 * x2;
			sy += y[i];
			sxy += x[i] * y[i];
			sx2y += x2 * y[i];
		}
		return solve3(n, s1, s2, sy, s1, s2, s3, sxy, s2, s3, s4, sx2y);
	}

	private static double[] solve2(double a11, double a12, double b1, double a21, double a22, double b2) {

		double det = a11 * a22 - a12 * a21;
		if(Math.abs(det) < 1.0e-18d) {
			return null;
		}
		return new double[]{(b1 * a22 - a12 * b2) / det, (a11 * b2 - b1 * a21) / det};
	}

	private static double[] solve3(double a11, double a12, double a13, double b1, double a21, double a22, double a23, double b2, double a31, double a32, double a33, double b3) {

		double[][] m = { //
				{a11, a12, a13, b1}, //
				{a21, a22, a23, b2}, //
				{a31, a32, a33, b3}//
		};
		for(int col = 0; col < 3; col++) {
			int pivot = col;
			for(int row = col + 1; row < 3; row++) {
				if(Math.abs(m[row][col]) > Math.abs(m[pivot][col])) {
					pivot = row;
				}
			}
			if(Math.abs(m[pivot][col]) < 1.0e-18d) {
				return null;
			}
			double[] swap = m[col];
			m[col] = m[pivot];
			m[pivot] = swap;
			double div = m[col][col];
			for(int k = col; k < 4; k++) {
				m[col][k] /= div;
			}
			for(int row = 0; row < 3; row++) {
				if(row == col) {
					continue;
				}
				double factor = m[row][col];
				for(int k = col; k < 4; k++) {
					m[row][k] -= factor * m[col][k];
				}
			}
		}
		return new double[]{m[0][3], m[1][3], m[2][3]};
	}
}
