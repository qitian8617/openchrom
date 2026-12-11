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

import java.util.ArrayList;
import java.util.List;

import org.eclipse.chemclipse.model.core.IChromatogram;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuAnalysisEngine;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuAnalysisResult;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuMethodSettings;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuPreferences;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuSampleInfo;
import net.openchrom.xxd.processor.supplier.baijiu.core.JointCalculation;
import net.openchrom.xxd.processor.supplier.baijiu.core.QuantResultArchive;
import net.openchrom.xxd.processor.supplier.baijiu.core.QuantitationMethod;
import net.openchrom.xxd.processor.supplier.baijiu.core.WorkingCurve;
import net.openchrom.xxd.processor.supplier.baijiu.ui.ChromatogramBridge;

/**
 * Marks open chromatograms as standards or samples and runs one joint pass.
 * This is not a copy of the HW-2000 dialog.
 */
public final class BaijiuJointCalculationDialog {

	private BaijiuJointCalculationDialog() {

	}

	public static void open(Shell parent, BaijiuMethodSettings settings, List<ChromatogramBridge.OpenChromatogram> open) {

		Shell shell = new Shell(parent, SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL);
		shell.setText("\u8054\u5408\u8ba1\u7b97");
		shell.setLayout(new org.eclipse.swt.layout.GridLayout(1, false));
		Label hint = new Label(shell, SWT.WRAP);
		hint.setText("\u6807\u51c6\u8c31\u56fe\u5148\u8ba1\u7b97\u5e76\u5b58\u6863\uff0c\u518d\u5b9a\u91cf\u6bcf\u4e2a\u6837\u54c1\u3002\u51fa\u9519\u65f6\u505c\u5728\u8be5\u8c31\u56fe\u5e76\u8bf4\u660e\u539f\u56e0\u3002");
		hint.setLayoutData(new GridData(400, SWT.DEFAULT));
		Combo mode = new Combo(shell, SWT.READ_ONLY);
		mode.setItems("\u6821\u6b63\u5f52\u4e00", "\u5355\u70b9\u6821\u6b63", "\u591a\u70b9\u6821\u6b63");
		mode.select(1);
		Composite factors = new Composite(shell, SWT.NONE);
		factors.setLayout(new org.eclipse.swt.layout.GridLayout(4, false));
		Text multiplier = labeled(factors, "\u4e58\u6570", settings.getConcentrationMultiplier());
		Text divisor = labeled(factors, "\u9664\u6570", settings.getConcentrationDivisor());
		Combo order = new Combo(factors, SWT.READ_ONLY);
		order.setItems("1 \u76f4\u7ebf", "2 \u629b\u7269\u7ebf");
		order.select(settings.getCurveOrder() >= 2 ? 1 : 0);
		Button origin = new Button(factors, SWT.CHECK);
		origin.setText("\u8fc7\u96f6");
		origin.setSelection(settings.isCurveThroughOrigin());
		boolean istd = settings.internalStandard() != null;
		List<Combo> roles = new ArrayList<>();
		List<Text> amounts = new ArrayList<>();
		for(ChromatogramBridge.OpenChromatogram chromatogram : open) {
			Composite row = new Composite(shell, SWT.NONE);
			row.setLayout(new org.eclipse.swt.layout.GridLayout(3, false));
			row.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
			Label name = new Label(row, SWT.NONE);
			name.setText(chromatogram.getLabel().isBlank() ? "\u8c31\u56fe" : chromatogram.getLabel());
			name.setLayoutData(new GridData(180, SWT.DEFAULT));
			Combo role = new Combo(row, SWT.READ_ONLY);
			role.setItems("\u4e0d\u53c2\u4e0e", "\u6807\u51c6", "\u6837\u54c1");
			role.select(0);
			roles.add(role);
			Text amount = new Text(row, SWT.BORDER);
			amount.setLayoutData(new GridData(80, SWT.DEFAULT));
			amount.setEnabled(istd);
			amount.setText(istd ? String.format(java.util.Locale.US, "%.4f", settings.getMixIstdGramsPerLiter()) : "");
			amounts.add(amount);
		}
		Button run = new Button(shell, SWT.PUSH);
		run.setText("\u5f00\u59cb");
		run.addListener(SWT.Selection, event -> execute(shell, settings, open, roles, amounts, mode, multiplier, divisor, order, origin, istd));
		shell.pack();
		shell.open();
		while(!shell.isDisposed()) {
			if(!shell.getDisplay().readAndDispatch()) {
				shell.getDisplay().sleep();
			}
		}
	}

	private static Text labeled(Composite parent, String title, double value) {

		Label label = new Label(parent, SWT.NONE);
		label.setText(title);
		Text text = new Text(parent, SWT.BORDER);
		text.setText(String.format(java.util.Locale.US, "%.4f", value));
		text.setLayoutData(new GridData(72, SWT.DEFAULT));
		return text;
	}

	private static void execute(Shell shell, BaijiuMethodSettings settings, List<ChromatogramBridge.OpenChromatogram> open, List<Combo> roles, List<Text> amounts, Combo mode, Text multiplier, Text divisor, Combo order, Button origin, boolean istd) {

		try {
			settings.setConcentrationMultiplier(Double.parseDouble(multiplier.getText().trim()));
			settings.setConcentrationDivisor(Double.parseDouble(divisor.getText().trim()));
		} catch(NumberFormatException e) {
			warn(shell, "\u4e58\u6570\u6216\u9664\u6570\u65e0\u6548\u3002");
			return;
		}
		settings.setCurveOrder(order.getSelectionIndex() == 1 ? 2 : 1);
		settings.setCurveThroughOrigin(origin.getSelection());
		List<JointCalculation.Injection> standards = new ArrayList<>();
		List<JointCalculation.Injection> samples = new ArrayList<>();
		List<ChromatogramBridge.OpenChromatogram> sampleChromatograms = new ArrayList<>();
		for(int i = 0; i < open.size(); i++) {
			int role = roles.get(i).getSelectionIndex();
			if(role <= 0) {
				continue;
			}
			double amount = Double.NaN;
			if(istd) {
				try {
					amount = Double.parseDouble(amounts.get(i).getText().trim().replace(',', '.'));
				} catch(NumberFormatException e) {
					warn(shell, open.get(i).getLabel() + " \u7684\u5185\u6807\u91cf\u65e0\u6548\u3002");
					return;
				}
			}
			IChromatogram chromatogram = open.get(i).getSelection().getChromatogram();
			JointCalculation.Injection injection = BaijiuAnalysisEngine.injection(open.get(i).getLabel(), chromatogram, settings, role == 1, amount);
			if(role == 1) {
				standards.add(injection);
			} else {
				samples.add(injection);
				sampleChromatograms.add(open.get(i));
			}
		}
		JointCalculation.Mode selected = switch(mode.getSelectionIndex()) {
			case 0 -> JointCalculation.Mode.CORRECTED_NORMALIZATION;
			case 2 -> JointCalculation.Mode.MULTI_POINT;
			default -> JointCalculation.Mode.SINGLE_POINT;
		};
		JointCalculation.Result result = JointCalculation.run(selected, standards, samples, istd, settings.getCurveOrder(), settings.isCurveThroughOrigin(), settings.getConcentrationMultiplier(), settings.getConcentrationDivisor());
		QuantResultArchive.clear();
		for(QuantResultArchive.Sheet sheet : result.standards) {
			QuantResultArchive.store(sheet.getSource(), sheet.getRows());
		}
		if(!result.ok) {
			warn(shell, (result.failedLabel.isBlank() ? "" : result.failedLabel + "\uff1a") + result.reason);
			return;
		}
		for(java.util.Map.Entry<String, Double> factor : result.responseFactors.entrySet()) {
			if(factor.getValue() != null && Double.isFinite(factor.getValue())) {
				settings.getResponseFactors().put(factor.getKey(), factor.getValue());
			}
		}
		for(java.util.Map.Entry<String, WorkingCurve> curve : result.curves.entrySet()) {
			settings.getWorkingCurves().put(curve.getKey(), curve.getValue());
		}
		QuantitationMethod quantitation = switch(selected) {
			case CORRECTED_NORMALIZATION -> QuantitationMethod.CORRECTED_NORMALIZATION;
			case MULTI_POINT -> QuantitationMethod.MULTI_POINT;
			default -> QuantitationMethod.SINGLE_POINT;
		};
		settings.setQuantitationMethod(quantitation);
		BaijiuPreferences.saveMethod(settings);
		for(int i = 0; i < sampleChromatograms.size(); i++) {
			IChromatogram chromatogram = sampleChromatograms.get(i).getSelection().getChromatogram();
			BaijiuAnalysisResult quantified = BaijiuAnalysisEngine.quantify(chromatogram, new BaijiuSampleInfo(), settings);
			if(!quantified.isSuccess()) {
				warn(shell, sampleChromatograms.get(i).getLabel() + "\uff1a" + quantified.getMessage());
				return;
			}
			BaijiuAnalysisEngine.applyToChromatogram(chromatogram, quantified, new BaijiuSampleInfo());
		}
		warn(shell, "\u8054\u5408\u8ba1\u7b97\u5b8c\u6210\u3002\u6807\u51c6 " + standards.size() + " \u5f20\uff0c\u6837\u54c1 " + samples.size() + " \u5f20\u3002");
		shell.dispose();
	}

	private static void warn(Shell shell, String message) {

		org.eclipse.swt.widgets.MessageBox box = new org.eclipse.swt.widgets.MessageBox(shell, SWT.ICON_INFORMATION);
		box.setText("\u8054\u5408\u8ba1\u7b97");
		box.setMessage(message);
		box.open();
	}
}
