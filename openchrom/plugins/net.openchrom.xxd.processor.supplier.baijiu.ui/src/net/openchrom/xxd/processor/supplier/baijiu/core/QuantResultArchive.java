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
import java.util.Collections;
import java.util.List;

/**
 * In-memory archive shared by every open chromatogram. It is not written
 * into a chromatogram file and is empty again when the workbench exits.
 * A new sheet must list the same components in the same order as the sheets
 * already stored.
 */
public final class QuantResultArchive {

	public static final class Row {

		private final String componentId;
		private final String name;
		private final double area;
		private final double height;
		private final double responseFactor;
		private final double concentration;
		private final double response;

		public Row(String componentId, String name, double area, double height, double responseFactor, double concentration) {

			this(componentId, name, area, height, responseFactor, concentration, area);
		}

		public Row(String componentId, String name, double area, double height, double responseFactor, double concentration, double response) {

			this.componentId = componentId == null ? "" : componentId;
			this.name = name == null ? "" : name;
			this.area = area;
			this.height = height;
			this.responseFactor = responseFactor;
			this.concentration = concentration;
			this.response = response;
		}

		public String getComponentId() {

			return componentId;
		}

		public String getName() {

			return name;
		}

		public double getArea() {

			return area;
		}

		public double getHeight() {

			return height;
		}

		public double getResponseFactor() {

			return responseFactor;
		}

		public double getConcentration() {

			return concentration;
		}

		public double getResponse() {

			return response;
		}
	}

	public static final class Sheet {

		private final String source;
		private final List<Row> rows;

		public Sheet(String source, List<Row> rows) {

			this.source = source == null ? "" : source;
			this.rows = rows == null ? List.of() : List.copyOf(rows);
		}

		public String getSource() {

			return source;
		}

		public List<Row> getRows() {

			return rows;
		}
	}

	private static final List<Sheet> SHEETS = new ArrayList<>();

	private QuantResultArchive() {

	}

	public static synchronized void clear() {

		SHEETS.clear();
	}

	public static synchronized int size() {

		return SHEETS.size();
	}

	public static synchronized List<Sheet> sheets() {

		return List.copyOf(SHEETS);
	}

	/**
	 * @return empty when stored, otherwise the reason it was refused
	 */
	public static synchronized String store(String source, List<Row> rows) {

		if(rows == null || rows.isEmpty()) {
			return "\u6ca1\u6709\u53ef\u5b58\u6863\u7684\u7ed3\u679c\u884c\u3002";
		}
		if(!SHEETS.isEmpty()) {
			List<Row> existing = SHEETS.get(0).getRows();
			if(existing.size() != rows.size()) {
				return "\u7ec4\u5206\u6570\u76ee\u4e0e\u5df2\u5b58\u6863\u4e0d\u4e00\u81f4\uff0c\u672a\u5199\u5165\u3002";
			}
			for(int i = 0; i < existing.size(); i++) {
				if(!existing.get(i).getComponentId().equals(rows.get(i).getComponentId())) {
					return "\u7ec4\u5206\u987a\u5e8f\u4e0e\u5df2\u5b58\u6863\u4e0d\u4e00\u81f4\uff0c\u672a\u5199\u5165\u3002";
				}
			}
		}
		SHEETS.add(new Sheet(source, rows));
		return "";
	}

	public static synchronized String remove(int index) {

		if(index < 0 || index >= SHEETS.size()) {
			return "\u6ca1\u6709\u8fd9\u4e00\u6863\u3002";
		}
		SHEETS.remove(index);
		return "";
	}

	/**
	 * Arithmetic mean of area, height, response factor, and concentration.
	 * A column that is not finite on every sheet is omitted (NaN).
	 */
	public static synchronized List<Row> average() {

		if(SHEETS.isEmpty()) {
			return List.of();
		}
		List<Row> first = SHEETS.get(0).getRows();
		List<Row> averaged = new ArrayList<>();
		for(int i = 0; i < first.size(); i++) {
			double area = mean(i, Row::getArea);
			double height = mean(i, Row::getHeight);
			double rf = mean(i, Row::getResponseFactor);
			double concentration = mean(i, Row::getConcentration);
			double response = mean(i, Row::getResponse);
			Row sample = first.get(i);
			averaged.add(new Row(sample.getComponentId(), sample.getName(), area, height, rf, concentration, response));
		}
		return Collections.unmodifiableList(averaged);
	}

	private static double mean(int index, java.util.function.ToDoubleFunction<Row> value) {

		double sum = 0.0d;
		int count = 0;
		for(Sheet sheet : SHEETS) {
			double current = value.applyAsDouble(sheet.getRows().get(index));
			if(Double.isFinite(current)) {
				sum += current;
				count++;
			}
		}
		return count == 0 ? Double.NaN : sum / count;
	}
}
