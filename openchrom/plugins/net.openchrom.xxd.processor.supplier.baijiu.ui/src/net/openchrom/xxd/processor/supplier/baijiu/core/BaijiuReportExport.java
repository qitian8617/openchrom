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

import java.io.IOException;
import java.nio.file.Path;

public final class BaijiuReportExport {

	private BaijiuReportExport() {
	}

	public static String toCsv(BaijiuSampleInfo sample, BaijiuMethodSettings settings, BaijiuAnalysisResult result) {

		return toCsv(sample, settings, result, BaijiuReportSupport.generatedAt());
	}

	public static String toCsv(BaijiuSampleInfo sample, BaijiuMethodSettings settings, BaijiuAnalysisResult result, String generatedAt) {

		return toDelimited(sample, settings, result, generatedAt, ',');
	}

	public static String toExcelCsv(BaijiuSampleInfo sample, BaijiuMethodSettings settings, BaijiuAnalysisResult result) {

		return toCsv(sample, settings, result);
	}

	public static String toExcelCsv(BaijiuSampleInfo sample, BaijiuMethodSettings settings, BaijiuAnalysisResult result, String generatedAt) {

		return toCsv(sample, settings, result, generatedAt);
	}

	public static void writeCsv(Path file, BaijiuSampleInfo sample, BaijiuMethodSettings settings, BaijiuAnalysisResult result) throws IOException {

		writeText(file, toCsv(sample, settings, result), false);
	}

	public static void writeCsv(Path file, BaijiuSampleInfo sample, BaijiuMethodSettings settings, BaijiuAnalysisResult result, String generatedAt) throws IOException {

		writeText(file, toCsv(sample, settings, result, generatedAt), false);
	}

	public static void writeExcelCsv(Path file, BaijiuSampleInfo sample, BaijiuMethodSettings settings, BaijiuAnalysisResult result) throws IOException {

		writeText(file, toExcelCsv(sample, settings, result), true);
	}

	public static void writeExcelCsv(Path file, BaijiuSampleInfo sample, BaijiuMethodSettings settings, BaijiuAnalysisResult result, String generatedAt) throws IOException {

		writeText(file, toExcelCsv(sample, settings, result, generatedAt), true);
	}

	public static void writeHtml(Path file, String html) throws IOException {

		writeText(file, html == null ? "" : html, false);
	}

	private static void writeText(Path file, String text, boolean excelBom) throws IOException {

		BaijiuFileSupport.writeUtf8(file, text, excelBom);
	}

	private static String toDelimited(BaijiuSampleInfo sample, BaijiuMethodSettings settings, BaijiuAnalysisResult result, String generatedAt, char delimiter) {

		String generated = generatedAt == null || generatedAt.isBlank() ? BaijiuReportSupport.generatedAt() : generatedAt;
		StringBuilder csv = new StringBuilder();
		csv.append(line(delimiter, BaijiuReportSupport.csvHeaders(settings)));
		if(result == null) {
			csv.append(dataLine(delimiter, sample, settings, null, result, generated));
			return csv.toString();
		}
		if(result.getRows().isEmpty()) {
			csv.append(dataLine(delimiter, sample, settings, null, result, generated));
			return csv.toString();
		}
		for(BaijiuQuantRow row : result.getRows()) {
			csv.append(dataLine(delimiter, sample, settings, row, result, generated));
		}
		return csv.toString();
	}

	private static String dataLine(char delimiter, BaijiuSampleInfo sample, BaijiuMethodSettings settings, BaijiuQuantRow row, BaijiuAnalysisResult result, String generated) {

		boolean internalStandard = BaijiuReportSupport.usesInternalStandard(settings);
		String compound = "";
		String rt = "";
		String area = "";
		String rf = "";
		String concentration = "";
		String remark = "";
		if(row != null) {
			compound = settings == null ? row.getCompound().getName() : settings.displayName(row.getCompound());
			rt = Double.isNaN(row.getMatchedRtMin()) ? "" : BaijiuReportSupport.formatCsv(row.getMatchedRtMin(), 3);
			area = row.getArea() <= 0.0d ? "" : BaijiuReportSupport.formatCsv(row.getArea(), 1);
			rf = row.getResponseFactor() == null ? "" : BaijiuReportSupport.formatCsv(row.getResponseFactor(), 4);
			if(row.getCompound().isInternalStandard()) {
				concentration = BaijiuTerms.ISTD;
			} else {
				concentration = row.getConcentrationGL() == null ? "" : BaijiuReportSupport.formatCsv(row.getConcentrationGL(), 4);
			}
			remark = BaijiuReportSupport.remark(settings, row);
		}
		java.util.List<String> cells = new java.util.ArrayList<>();
		cells.add(sample == null ? "" : sample.getSampleNo());
		cells.add(sample == null ? "" : sample.getLiquorName());
		cells.add(sample == null ? "" : sample.getBatchNo());
		cells.add(BaijiuReportSupport.csvCell(BaijiuReportSupport.aroma(sample)));
		cells.add(sample == null ? "" : BaijiuReportSupport.formatCsv(sample.getAbvPercent(), 2));
		cells.add(BaijiuReportSupport.csvCell(BaijiuReportSupport.rawMaterial(sample)));
		cells.add(BaijiuReportSupport.csvCell(BaijiuReportSupport.analyst(sample, result)));
		cells.add(BaijiuReportSupport.analysisDate(sample, result));
		cells.add(settings == null ? "" : settings.getMethodName());
		cells.add(settings == null ? "" : settings.getColumnSummary());
		if(internalStandard) {
			cells.add(settings.getIstdName());
			cells.add(BaijiuReportSupport.spikeText(settings));
		}
		cells.add(settings == null ? "" : settings.getOvenProgram());
		cells.add(compound);
		cells.add(rt);
		cells.add(area);
		cells.add(rf);
		cells.add(concentration);
		cells.add(remark);
		cells.add(generated);
		return line(delimiter, cells.toArray(new String[0]));
	}

	private static String line(char delimiter, String... cells) {

		StringBuilder line = new StringBuilder();
		for(int i = 0; i < cells.length; i++) {
			if(i > 0) {
				line.append(delimiter);
			}
			line.append(quote(cells[i] == null ? "" : cells[i], delimiter));
		}
		line.append('\n');
		return line.toString();
	}

	private static String quote(String value, char delimiter) {

		String text = BaijiuFileSupport.safeCsvText(value);
		boolean need = text.indexOf(delimiter) >= 0 || text.indexOf('"') >= 0 || text.indexOf('\n') >= 0;
		String escaped = text.replace("\"", "\"\"");
		return need ? "\"" + escaped + "\"" : escaped;
	}
}
