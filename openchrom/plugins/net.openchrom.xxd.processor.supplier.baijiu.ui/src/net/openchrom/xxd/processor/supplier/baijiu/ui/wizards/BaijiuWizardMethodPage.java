/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.xxd.processor.supplier.baijiu.ui.wizards;

import org.eclipse.jface.wizard.WizardPage;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Text;

import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuCalibrationGate;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuLicenseGate;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuMethodSettings;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuReportSupport;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuSampleInfo;
import net.openchrom.xxd.processor.supplier.baijiu.ui.shell.BaijiuPlantLayout;

public class BaijiuWizardMethodPage extends WizardPage {

	private final BaijiuWorkflowWizard wizard;
	private Text sampleNo;
	private Text liquorName;
	private Text batchNo;
	private Text analyst;

	public BaijiuWizardMethodPage(BaijiuWorkflowWizard wizard) {

		super("method");
		this.wizard = wizard;
		setTitle("① 方法与样品");
		setDescription("确认当前方法与样品信息。新方法从空白组分表开始。定量前须先完成校正。");
	}

	@Override
	public void createControl(Composite parent) {

		Composite root = BaijiuPlantLayout.tabBody(parent);
		BaijiuMethodSettings settings = wizard.getSettings();
		BaijiuSampleInfo sample = wizard.getSample();
		label(root, "方法：" + settings.getMethodName() + "    柱：" + settings.getColumnSummary());
		if(settings.internalStandard() != null) {
			label(root, "内标：" + settings.getIstdName() + "    储备液 " + settings.getIstdStockGramsPerLiter() + " g/L    加标 " + settings.getSampleVolumeMl() + "+" + settings.getIstdVolumeMl() + " mL");
		}
		String license = BaijiuLicenseGate.blockingMessage();
		label(root, license == null ? BaijiuLicenseGate.statusLine() : license);
		String gate = BaijiuCalibrationGate.blockingMessage(settings);
		label(root, gate == null ? BaijiuCalibrationGate.OPERATOR_HINT : gate);
		Composite ids = BaijiuPlantLayout.row(root, 2);
		sampleNo = BaijiuPlantLayout.labeledText(ids, BaijiuReportSupport.SAMPLE_NO, BaijiuPlantLayout.SAMPLE_ID);
		sampleNo.setText(value(sample.getSampleNo()));
		Composite names = BaijiuPlantLayout.row(root, 2);
		liquorName = BaijiuPlantLayout.labeledText(names, BaijiuReportSupport.LIQUOR_NAME, BaijiuPlantLayout.SAMPLE_NAME);
		liquorName.setText(value(sample.getLiquorName()));
		Composite meta = BaijiuPlantLayout.row(root, 2);
		batchNo = BaijiuPlantLayout.labeledText(meta, BaijiuReportSupport.BATCH_NO, BaijiuPlantLayout.SAMPLE_ID);
		batchNo.setText(value(sample.getBatchNo()));
		Composite people = BaijiuPlantLayout.row(root, 2);
		analyst = BaijiuPlantLayout.labeledText(people, BaijiuReportSupport.ANALYST, BaijiuPlantLayout.PERSON);
		analyst.setText(value(sample.getAnalyst()));
		watch(sampleNo);
		watch(liquorName);
		watch(batchNo);
		watch(analyst);
		setControl(BaijiuPlantLayout.tabControlOf(root));
		setPageComplete(true);
	}

	private void watch(Text text) {

		text.addModifyListener(e -> wizard.invalidateResult());
	}

	@Override
	public void setVisible(boolean visible) {

		if(!visible) {
			collect();
		}
		super.setVisible(visible);
	}

	public boolean collect() {

		BaijiuSampleInfo sample = wizard.getSample();
		if(sampleNo == null || sampleNo.isDisposed()) {
			return true;
		}
		sample.setSampleNo(sampleNo.getText());
		sample.setLiquorName(liquorName.getText());
		sample.setBatchNo(batchNo.getText());
		sample.setAnalyst(analyst.getText());
		return true;
	}

	private static void label(Composite parent, String text) {

		BaijiuPlantLayout.hint(parent, text);
	}

	private static String value(String text) {

		return text == null ? "" : text;
	}
}
