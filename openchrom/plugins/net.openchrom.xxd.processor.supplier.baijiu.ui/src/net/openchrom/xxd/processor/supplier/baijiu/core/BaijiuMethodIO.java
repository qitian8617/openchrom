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
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

public final class BaijiuMethodIO {

	public static final String FILE_EXTENSION = "*.bjm";
	public static final String EXAMPLE_METHOD_RESOURCE = "example-method.bjm";
	public static final String EXAMPLE_METHOD_NAME = "\u793a\u4f8b\u65b9\u6cd5";

	private BaijiuMethodIO() {
	}

	/**
	 * Operator-facing example: three named components, no internal standard,
	 * and no flavor-pack rows. A new method still starts blank.
	 */
	public static void restoreExampleMethod(BaijiuMethodSettings settings) {

		if(settings == null) {
			return;
		}
		Properties properties = loadResource(EXAMPLE_METHOD_RESOURCE);
		if(properties.isEmpty()) {
			settings.replaceWith(fallbackExampleMethod());
			return;
		}
		replaceFromProperties(settings, properties);
	}

	private static BaijiuMethodSettings fallbackExampleMethod() {

		BaijiuMethodSettings example = BaijiuMethodSettings.blank();
		example.setMethodName(EXAMPLE_METHOD_NAME);
		BaijiuCompound first = example.addComponent("\u7ec4\u5206A", 1.20d, 0.10d, true);
		BaijiuCompound second = example.addComponent("\u7ec4\u5206B", 2.40d, 0.10d, true);
		BaijiuCompound third = example.addComponent("\u7ec4\u5206C", 3.60d, 0.10d, true);
		example.getMixGramsPerLiter().put(first.getId(), 1.0d);
		example.getMixGramsPerLiter().put(second.getId(), 2.0d);
		example.getMixGramsPerLiter().put(third.getId(), 0.5d);
		return example;
	}

	public static void load(Path file, BaijiuMethodSettings settings) throws IOException {

		Properties properties = new Properties();
		try(Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			properties.load(reader);
		}
		replaceFromProperties(settings, properties);
	}

	public static void loadProperties(BaijiuMethodSettings settings, Properties properties) {

		replaceFromProperties(settings, properties);
	}

	public static void save(Path file, BaijiuMethodSettings settings) throws IOException {

		Properties properties = toProperties(settings);
		java.io.StringWriter writer = new java.io.StringWriter();
		properties.store(writer, "GC workstation method");
		BaijiuFileSupport.writeUtf8(file, writer.toString(), false);
	}

	private static void replaceFromProperties(BaijiuMethodSettings settings, Properties properties) {

		if(settings == null || properties == null) {
			return;
		}
		Properties working = properties;
		if(!properties.containsKey("component.order")) {
			working = new Properties();
			working.putAll(properties);
			working.setProperty("component.order", discoverComponentOrder(properties));
		}
		BaijiuMethodSettings fresh = BaijiuMethodSettings.blank();
		apply(fresh, working, true);
		settings.replaceWith(fresh);
	}

	private static Properties loadResource(String name) {

		Properties properties = new Properties();
		try(InputStream in = BaijiuMethodIO.class.getResourceAsStream(name)) {
			if(in != null) {
				properties.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
			}
		} catch(IOException e) {
			// keep empty; callers still have structural defaults
		}
		return properties;
	}

	/**
	 * Old files may list {@code compound.<id>.*} without {@code component.order},
	 * and may still contain an aroma or GB 2757 key. Those extra keys are ignored.
	 */
	private static String discoverComponentOrder(Properties properties) {

		java.util.LinkedHashSet<String> ids = new java.util.LinkedHashSet<>();
		for(String key : properties.stringPropertyNames()) {
			if(!key.startsWith("compound.")) {
				continue;
			}
			String rest = key.substring("compound.".length());
			int dot = rest.indexOf('.');
			if(dot <= 0) {
				continue;
			}
			ids.add(rest.substring(0, dot));
		}
		return String.join(",", ids);
	}

	public static void apply(BaijiuMethodSettings settings, Properties properties, boolean overwriteExisting) {

		if(settings == null || properties == null) {
			return;
		}
		putText(settings::setMethodName, properties, "method.name", overwriteExisting, settings.getMethodName());
		putText(settings::setColumnSummary, properties, "column.summary", overwriteExisting, settings.getColumnSummary());
		putText(settings::setOvenProgram, properties, "oven.program", overwriteExisting, settings.getOvenProgram());
		putDouble(value -> settings.setSamplingRateHz(value), properties, "sampling.hz", overwriteExisting, settings.getSamplingRateHz());
		putDouble(value -> settings.setRunTimeMin(value), properties, "runtime.min", overwriteExisting, settings.getRunTimeMin());
		putText(settings::setIstdName, properties, "istd.name", overwriteExisting, settings.getIstdName());
		putDouble(settings::setIstdStockGramsPerLiter, properties, "istd.stock.gl", overwriteExisting, settings.getIstdStockGramsPerLiter());
		putDouble(settings::setMixIstdGramsPerLiter, properties, "mix.istd.gl", overwriteExisting, settings.getMixIstdGramsPerLiter());
		putDouble(settings::setSampleVolumeMl, properties, "volume.sample.ml", overwriteExisting, settings.getSampleVolumeMl());
		putDouble(settings::setIstdVolumeMl, properties, "volume.istd.ml", overwriteExisting, settings.getIstdVolumeMl());
		putDouble(settings::setDefaultWindowMin, properties, "rt.window.min", overwriteExisting, settings.getDefaultWindowMin());
		putDouble(settings::setInstrumentRtOffsetMin, properties, "instrument.rt.offset.min", overwriteExisting, settings.getInstrumentRtOffsetMin());
		putText(settings::setCarrierGas, properties, "gas.carrier", overwriteExisting, settings.getCarrierGas());
		putText(settings::setSplitRatio, properties, "gas.split", overwriteExisting, settings.getSplitRatio());
		putText(settings::setInjectorTempC, properties, "gas.injector.c", overwriteExisting, settings.getInjectorTempC());
		putText(settings::setDetectorTempC, properties, "gas.detector.c", overwriteExisting, settings.getDetectorTempC());
		applyQuantitation(settings, properties, overwriteExisting);
		if(properties.containsKey("component.order")) {
			applyExplicitComponents(settings, properties, overwriteExisting);
			if(overwriteExisting || settings.getCalibrationPoints().isEmpty()) {
				readCalibration(settings, properties);
			}
			return;
		}
		double offset = settings.getInstrumentRtOffsetMin();
		for(BaijiuCompound compound : BaijiuCatalog.compounds()) {
			String id = compound.getId();
			String name = properties.getProperty("compound." + id + ".name");
			if(name != null && !name.isBlank() && (overwriteExisting || !settings.getCompoundNames().containsKey(id))) {
				settings.getCompoundNames().put(id, name.trim());
			}
			putCompoundDouble(settings.getInstrumentRtMin(), properties, "compound." + id + ".rt", overwriteExisting);
			if(!settings.getInstrumentRtMin().containsKey(id)) {
				settings.getInstrumentRtMin().put(id, compound.getVendorRtMin() + offset);
			}
			putCompoundDouble(settings.getWindowMin(), properties, "compound." + id + ".window", overwriteExisting);
			putCompoundDouble(settings.getMixGramsPerLiter(), properties, "compound." + id + ".mix", overwriteExisting);
			putCompoundDouble(settings.getResponseFactors(), properties, "compound." + id + ".rf", overwriteExisting);
			putCompoundDouble(settings.getManualAssignmentsRtMin(), properties, "compound." + id + ".assigned.rt", overwriteExisting);
			putCompoundBoolean(settings.getQuantified(), properties, "compound." + id + ".quantify", overwriteExisting);
		}
		if(overwriteExisting || settings.getCalibrationPoints().isEmpty()) {
			readCalibration(settings, properties);
		}
	}

	public static Properties toProperties(BaijiuMethodSettings settings) {

		Properties properties = new Properties();
		if(settings == null) {
			return properties;
		}
		properties.setProperty("method.name", settings.getMethodName());
		properties.setProperty("column.summary", settings.getColumnSummary());
		properties.setProperty("oven.program", settings.getOvenProgram());
		properties.setProperty("sampling.hz", format(settings.getSamplingRateHz()));
		properties.setProperty("runtime.min", format(settings.getRunTimeMin()));
		properties.setProperty("istd.name", settings.getIstdName());
		properties.setProperty("istd.stock.gl", format(settings.getIstdStockGramsPerLiter()));
		properties.setProperty("mix.istd.gl", format(settings.getMixIstdGramsPerLiter()));
		properties.setProperty("volume.sample.ml", format(settings.getSampleVolumeMl()));
		properties.setProperty("volume.istd.ml", format(settings.getIstdVolumeMl()));
		properties.setProperty("rt.window.min", format(settings.getDefaultWindowMin()));
		properties.setProperty("instrument.rt.offset.min", format(settings.getInstrumentRtOffsetMin()));
		properties.setProperty("gas.carrier", settings.getCarrierGas());
		properties.setProperty("gas.split", settings.getSplitRatio());
		properties.setProperty("gas.injector.c", settings.getInjectorTempC());
		properties.setProperty("gas.detector.c", settings.getDetectorTempC());
		properties.setProperty("quant.method", settings.getQuantitationMethod().name());
		properties.setProperty("quant.height", Boolean.toString(settings.isQuantifyByHeight()));
		properties.setProperty("quant.multiplier", format(settings.getConcentrationMultiplier()));
		properties.setProperty("quant.divisor", format(settings.getConcentrationDivisor()));
		properties.setProperty("curve.order", Integer.toString(settings.getCurveOrder()));
		properties.setProperty("curve.origin", Boolean.toString(settings.isCurveThroughOrigin()));
		for(java.util.Map.Entry<String, WorkingCurve> curve : settings.getWorkingCurves().entrySet()) {
			if(curve.getValue() != null && curve.getValue().isValid()) {
				properties.setProperty("curve." + curve.getKey(), curve.getValue().format());
			}
		}
		if(settings.isExplicitComponents()) {
			properties.setProperty("component.order", settings.componentOrderCsv());
		}
		for(BaijiuCompound compound : settings.components()) {
			String id = compound.getId();
			String name = settings.getCompoundNames().get(id);
			if(name != null && !name.isBlank()) {
				properties.setProperty("compound." + id + ".name", name);
			}
			putIfPresent(properties, "compound." + id + ".rt", settings.getInstrumentRtMin().get(id));
			putIfPresent(properties, "compound." + id + ".window", settings.getWindowMin().get(id));
			putIfPresent(properties, "compound." + id + ".mix", settings.getMixGramsPerLiter().get(id));
			putIfPresent(properties, "compound." + id + ".rf", settings.getResponseFactors().get(id));
			putIfPresent(properties, "compound." + id + ".assigned.rt", settings.getManualAssignmentsRtMin().get(id));
			properties.setProperty("compound." + id + ".quantify", formatBoolean(settings.isQuantified(compound)));
			if(BaijiuCatalog.byId(id) == null) {
				properties.setProperty("compound." + id + ".istd", formatBoolean(compound.isInternalStandard()));
			}
		}
		writeCalibration(settings, properties);
		return properties;
	}

	static void writeCalibration(BaijiuMethodSettings settings, Properties properties) {

		if(settings == null || properties == null) {
			return;
		}
		List<BaijiuCalibrationPoint> points = settings.getCalibrationPoints();
		if(points.isEmpty() && settings.getCalibrationFits().isEmpty()) {
			return;
		}
		properties.setProperty("cal.point.count", Integer.toString(points.size()));
		for(int i = 0; i < points.size(); i++) {
			BaijiuCalibrationPoint point = points.get(i);
			String prefix = "cal.point." + i + ".";
			properties.setProperty(prefix + "label", point.getLabel());
			properties.setProperty(prefix + "source", point.getSource());
			putSigned(properties, prefix + "scale", point.getMixScale());
			putSigned(properties, prefix + "istd.area", point.getIstdArea());
			for(BaijiuCompound compound : settings.components()) {
				if(compound.isInternalStandard()) {
					continue;
				}
				putSigned(properties, prefix + compound.getId() + ".conc", point.concentrationGL(compound.getId()));
				putSigned(properties, prefix + compound.getId() + ".area", point.area(compound.getId()));
			}
		}
		for(BaijiuCompound compound : settings.components()) {
			BaijiuLinearFit fit = settings.getCalibrationFits().get(compound.getId());
			if(fit == null) {
				continue;
			}
			String prefix = "cal.fit." + compound.getId() + ".";
			properties.setProperty(prefix + "n", Integer.toString(fit.getN()));
			putSigned(properties, prefix + "slope", fit.getSlope());
			putSigned(properties, prefix + "intercept", fit.getIntercept());
			putSigned(properties, prefix + "r2", fit.getRSquared());
			putSigned(properties, prefix + "rf", fit.getEffectiveRf());
		}
	}

	static void readCalibration(BaijiuMethodSettings settings, Properties properties) {

		if(settings == null || properties == null) {
			return;
		}
		settings.clearCalibrationTable();
		int count = parseInt(properties.getProperty("cal.point.count"), 0);
		for(int i = 0; i < count; i++) {
			String prefix = "cal.point." + i + ".";
			BaijiuCalibrationPoint point = new BaijiuCalibrationPoint();
			point.setLabel(text(properties.getProperty(prefix + "label"), "L" + (i + 1)));
			point.setSource(text(properties.getProperty(prefix + "source"), ""));
			point.setMixScale(parseDouble(properties.getProperty(prefix + "scale"), 1.0d));
			point.setIstdArea(parseDouble(properties.getProperty(prefix + "istd.area"), Double.NaN));
			for(BaijiuCompound compound : settings.components()) {
				if(compound.isInternalStandard()) {
					continue;
				}
				double conc = parseDouble(properties.getProperty(prefix + compound.getId() + ".conc"), Double.NaN);
				double area = parseDouble(properties.getProperty(prefix + compound.getId() + ".area"), Double.NaN);
				if(Double.isFinite(conc) && conc > 0.0d) {
					point.getConcentrationGL().put(compound.getId(), conc);
				}
				if(Double.isFinite(area) && area > 0.0d) {
					point.getArea().put(compound.getId(), area);
				}
			}
			settings.getCalibrationPoints().add(point);
		}
		for(BaijiuCompound compound : settings.components()) {
			String prefix = "cal.fit." + compound.getId() + ".";
			if(!properties.containsKey(prefix + "n") && !properties.containsKey(prefix + "rf")) {
				continue;
			}
			int n = parseInt(properties.getProperty(prefix + "n"), 0);
			double slope = parseDouble(properties.getProperty(prefix + "slope"), Double.NaN);
			double intercept = parseDouble(properties.getProperty(prefix + "intercept"), Double.NaN);
			double r2 = parseDouble(properties.getProperty(prefix + "r2"), Double.NaN);
			double rf = parseDouble(properties.getProperty(prefix + "rf"), Double.NaN);
			BaijiuLinearFit fit = BaijiuLinearFit.stored(n, slope, intercept, r2, rf);
			if(fit.isValid()) {
				settings.getCalibrationFits().put(compound.getId(), fit);
			}
		}
	}

	private static void applyExplicitComponents(BaijiuMethodSettings settings, Properties properties, boolean overwriteExisting) {

		settings.markExplicit(properties.getProperty("component.order"));
		for(String id : settings.componentIds()) {
			String name = properties.getProperty("compound." + id + ".name");
			double rt = parseDouble(properties.getProperty("compound." + id + ".rt"), Double.NaN);
			boolean internalStandard = Boolean.TRUE.equals(parseBoolean(properties.getProperty("compound." + id + ".istd")));
			if(BaijiuCatalog.byId(id) == null) {
				String label = name == null || name.isBlank() ? id : name.trim();
				settings.defineCustom(id, label, Double.isNaN(rt) ? 0.0d : rt, internalStandard);
			}
			if(name != null && !name.isBlank() && (overwriteExisting || !settings.getCompoundNames().containsKey(id))) {
				settings.getCompoundNames().put(id, name.trim());
			}
			putCompoundDouble(settings.getInstrumentRtMin(), properties, "compound." + id + ".rt", overwriteExisting);
			putCompoundDouble(settings.getWindowMin(), properties, "compound." + id + ".window", overwriteExisting);
			putCompoundDouble(settings.getMixGramsPerLiter(), properties, "compound." + id + ".mix", overwriteExisting);
			putCompoundDouble(settings.getResponseFactors(), properties, "compound." + id + ".rf", overwriteExisting);
			putCompoundDouble(settings.getManualAssignmentsRtMin(), properties, "compound." + id + ".assigned.rt", overwriteExisting);
			putCompoundBoolean(settings.getQuantified(), properties, "compound." + id + ".quantify", overwriteExisting);
		}
	}

	private static void applyQuantitation(BaijiuMethodSettings settings, Properties properties, boolean overwrite) {

		if(properties.containsKey("quant.method")) {
			settings.setQuantitationMethod(QuantitationMethod.fromLabel(properties.getProperty("quant.method")));
		}
		if(properties.containsKey("quant.height")) {
			settings.setQuantifyByHeight(Boolean.parseBoolean(properties.getProperty("quant.height")));
		}
		putDouble(settings::setConcentrationMultiplier, properties, "quant.multiplier", true, settings.getConcentrationMultiplier());
		putDouble(settings::setConcentrationDivisor, properties, "quant.divisor", true, settings.getConcentrationDivisor());
		if(properties.containsKey("curve.order")) {
			settings.setCurveOrder((int)parseDouble(properties.getProperty("curve.order"), settings.getCurveOrder()));
		}
		if(properties.containsKey("curve.origin")) {
			settings.setCurveThroughOrigin(Boolean.parseBoolean(properties.getProperty("curve.origin")));
		}
		if(overwrite) {
			settings.getWorkingCurves().clear();
		}
		for(String key : properties.stringPropertyNames()) {
			if(key.startsWith("curve.") && !"curve.order".equals(key) && !"curve.origin".equals(key)) {
				WorkingCurve curve = WorkingCurve.parse(properties.getProperty(key));
				if(curve.isValid()) {
					settings.getWorkingCurves().put(key.substring("curve.".length()), curve);
				}
			}
		}
	}

	private static void putText(java.util.function.Consumer<String> setter, Properties properties, String key, boolean overwrite, String current) {

		String value = properties.getProperty(key);
		if(value == null) {
			return;
		}
		if(overwrite || current == null || current.isBlank()) {
			setter.accept(value);
		}
	}

	private static void putDouble(java.util.function.DoubleConsumer setter, Properties properties, String key, boolean overwrite, double current) {

		if(!properties.containsKey(key)) {
			return;
		}
		if(overwrite || Double.isNaN(current) || current == 0.0d) {
			setter.accept(parseDouble(properties.getProperty(key), current));
		}
	}

	private static void putCompoundDouble(java.util.Map<String, Double> target, Properties properties, String key, boolean overwrite) {

		if(!properties.containsKey(key)) {
			return;
		}
		String id = key.substring("compound.".length(), key.indexOf('.', "compound.".length()));
		if(!overwrite && target.containsKey(id)) {
			return;
		}
		double value = parseDouble(properties.getProperty(key), Double.NaN);
		if(!Double.isNaN(value) && value >= 0.0d) {
			target.put(id, value);
		}
	}

	private static void putCompoundBoolean(java.util.Map<String, Boolean> target, Properties properties, String key, boolean overwrite) {

		if(!properties.containsKey(key)) {
			return;
		}
		String id = key.substring("compound.".length(), key.indexOf('.', "compound.".length()));
		if(!overwrite && target.containsKey(id)) {
			return;
		}
		Boolean value = parseBoolean(properties.getProperty(key));
		if(value != null) {
			target.put(id, value);
		}
	}

	private static void putIfPresent(Properties properties, String key, Double value) {

		if(value != null && !value.isNaN() && value >= 0.0d) {
			properties.setProperty(key, format(value));
		}
	}

	private static Boolean parseBoolean(String text) {

		if(text == null || text.isBlank()) {
			return null;
		}
		String value = text.trim().toLowerCase(java.util.Locale.ROOT);
		if("true".equals(value) || "yes".equals(value) || "1".equals(value) || "\u662f".equals(value)) {
			return Boolean.TRUE;
		}
		if("false".equals(value) || "no".equals(value) || "0".equals(value) || "\u5426".equals(value)) {
			return Boolean.FALSE;
		}
		return null;
	}

	private static String formatBoolean(boolean value) {

		return value ? "true" : "false";
	}

	private static void putSigned(Properties properties, String key, double value) {

		if(Double.isFinite(value)) {
			properties.setProperty(key, format(value));
		}
	}

	private static String text(String value, String fallback) {

		if(value == null || value.isBlank()) {
			return fallback;
		}
		return value.trim();
	}

	private static int parseInt(String text, int fallback) {

		if(text == null || text.isBlank()) {
			return fallback;
		}
		try {
			return Integer.parseInt(text.trim());
		} catch(NumberFormatException e) {
			return fallback;
		}
	}

	private static double parseDouble(String text, double fallback) {

		if(text == null || text.isBlank()) {
			return fallback;
		}
		try {
			return Double.parseDouble(text.trim().replace(',', '.'));
		} catch(NumberFormatException e) {
			return fallback;
		}
	}

	private static String format(double value) {

		if(Double.isNaN(value)) {
			return "";
		}
		return Double.toString(value);
	}
}
