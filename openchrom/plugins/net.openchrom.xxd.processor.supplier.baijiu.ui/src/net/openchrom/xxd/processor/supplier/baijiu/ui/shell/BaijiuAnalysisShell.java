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

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import org.eclipse.chemclipse.model.core.IChromatogram;
import org.eclipse.chemclipse.model.core.IPeak;
import org.eclipse.chemclipse.model.selection.IChromatogramSelection;
import org.eclipse.e4.core.contexts.IEclipseContext;
import org.eclipse.e4.core.services.events.IEventBroker;
import org.eclipse.e4.ui.model.application.ui.MUIElement;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.workbench.UIEvents;
import org.eclipse.e4.ui.workbench.modeling.EPartService;
import org.osgi.service.event.Event;
import org.osgi.service.event.EventHandler;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;

import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuAnalysisEngine;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuAnalysisResult;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuAromaType;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuCalibrationGate;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuCalibrationPoint;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuCatalog;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuCompound;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuLicenseGate;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuLinearFit;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuMethodIO;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuMethodSettings;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuMultipointCalibration;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuPeakBounds;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuPreferences;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuQuantRow;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuRawMaterial;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuRecommendedIntegration;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuReportExport;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuReportHeader;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuSampleInfo;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuTerms;
import net.openchrom.xxd.processor.supplier.baijiu.core.Gb2757Result;
import net.openchrom.xxd.processor.supplier.baijiu.core.PeakMatchResult;
import net.openchrom.xxd.processor.supplier.baijiu.core.PeakMatcher;
import net.openchrom.xxd.processor.supplier.baijiu.ui.BaijiuPerspectiveIds;
import net.openchrom.xxd.processor.supplier.baijiu.ui.ChromatogramBridge;

public final class BaijiuAnalysisShell {

	private IChromatogramSelection chromatogramSelection;
	private EPartService partService;
	private BaijiuMethodSettings settings;
	private PeakMatchResult lastMatch;

	private Text methodName;
	private Text columnSummary;
	private Text ovenProgram;
	private Text samplingHz;
	private Text runTimeMin;
	private Text istdName;
	private Combo aromaTemplate;
	private Text carrierGas;
	private Text splitRatio;
	private Text injectorTemp;
	private Text detectorTemp;
	private Text sampleNo;
	private Text liquorName;
	private Text batchNo;
	private Combo aroma;
	private Text abv;
	private Text analyst;
	private Text dateText;
	private Combo rawMaterial;
	private Text istdStock;
	private Text mixIstd;
	private Text sampleMl;
	private Text istdMl;
	private Text windowMin;
	private Text grainLimit;
	private Text otherLimit;
	private Label injectedIstd;
	private Label chromatogramLabel;
	private Label headerChromatogram;
	private Label status;
	private Label gbVerdict;
	private Label gbMeasured;
	private Label gbConversion;
	private Label gbLimit;
	private Label gbSource;
	private Table resultTable;
	private Table methodTable;
	private Table matchTable;
	private Table unmatchedTable;
	private Text editName;
	private Text editRt;
	private Text editWindow;
	private Text editMix;
	private Text editRf;
	private Button editQuantify;
	private Button editGb2757;
	private Text peakStart;
	private Text peakStop;
	private Combo assignCompound;
	private BaijiuCompound selectedCompound;
	private IPeak selectedUnmatchedPeak;
	private IPeak selectedMatchedPeak;
	private Text mixScale;
	private Button scaleAreas;
	private Label mixLevelHint;
	private Label multipointStatus;
	private Table pointTable;
	private Table fitTable;
	private CTabFolder tabs;
	private BaijiuReportHeaderForm reportHeader;
	private boolean dialogChrome;

	private BaijiuAnalysisShell(IChromatogramSelection chromatogramSelection, EPartService partService) {

		this.chromatogramSelection = chromatogramSelection;
		this.partService = partService;
		this.settings = BaijiuPreferences.loadMethod();
	}

	public static void open(Shell parent, IChromatogramSelection chromatogramSelection, EPartService partService) {

		BaijiuAnalysisShell ui = new BaijiuAnalysisShell(chromatogramSelection, partService);
		ui.openShell(parent);
	}

	/**
	 * Embed the same analysis UI in a workbench part (dedicated shell). No
	 * modal loop; community still uses {@link #open(Shell, IChromatogramSelection, EPartService)}.
	 */
	public static void createIn(Composite parent, IChromatogramSelection chromatogramSelection, EPartService partService) {

		BaijiuAnalysisShell ui = new BaijiuAnalysisShell(chromatogramSelection, partService);
		ui.createControls(parent, false);
	}

	private void openShell(Shell parent) {

		Shell shell = new Shell(parent, SWT.SHELL_TRIM | SWT.APPLICATION_MODAL);
		shell.setText("\u7ed3\u679c");
		shell.setLayout(new GridLayout(1, false));
		shell.setSize(1180, 860);
		createControls(shell, true);
		shell.open();
		Display display = parent.getDisplay();
		while(!shell.isDisposed()) {
			if(!display.readAndDispatch()) {
				display.sleep();
			}
		}
	}

	private void createControls(Composite parent, boolean dialogChrome) {

		this.dialogChrome = dialogChrome;
		Composite root = BaijiuPlantLayout.pageBody(parent);
		createWorkflowHeader(root);
		tabs = BaijiuPlantTabs.create(root);
		tabs.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

		CTabItem sampleTab = new CTabItem(tabs, SWT.NONE);
		sampleTab.setText("\u6837\u54c1");
		sampleTab.setControl(createSampleTab(tabs));

		CTabItem methodTab = new CTabItem(tabs, SWT.NONE);
		methodTab.setText("\u7ec4\u5206\u65b9\u6cd5");
		methodTab.setControl(createMethodTab(tabs));

		CTabItem calTab = new CTabItem(tabs, SWT.NONE);
		calTab.setText("\u6821\u6b63");
		calTab.setControl(createMultipointTab(tabs));

		CTabItem quantTab = new CTabItem(tabs, SWT.NONE);
		quantTab.setText("\u5b9a\u91cf");
		quantTab.setControl(createMatchTab(tabs));

		CTabItem reportTab = new CTabItem(tabs, SWT.NONE);
		reportTab.setText("\u62a5\u544a");
		reportTab.setControl(createReportTab(tabs));
		BaijiuPlantLayout.constrainToClient(tabs);

		status = BaijiuPlantLayout.hint(root, "");

		loadFields();
		refreshChromatogramLabel();
		installChromatogramWatch(parent);
		fillMethodTable();
		fillMatchTables();
		fillMultipointTables();
		updateInjectedLabel();
	}

	private void createWorkflowHeader(Composite parent) {

		Composite row = BaijiuPlantLayout.row(parent, 1);
		headerChromatogram = new Label(row, SWT.NONE);
		headerChromatogram.setText("\u5f53\u524d\u8c31\u56fe\uff1a\u672a\u6253\u5f00");
		BaijiuPlantLayout.card(headerChromatogram);
	}

	private Composite createReportTab(Composite parent) {

		BaijiuPlantLayout.WorkbenchPage page = BaijiuPlantLayout.railTab(parent);
		Composite root = page.main();
		Composite rail = page.rail();
		BaijiuPlantLayout.hint(root, "\u5b9a\u91cf\u5b8c\u6210\u540e\u9884\u89c8\u62a5\u544a\u3002\u8bb8\u53ef\u95e8\u4e0e\u5b9a\u91cf\u5f15\u64ce\u4e0d\u53d8\uff1b\u672c\u9875\u53ea\u6253\u5f00\u5df2\u6709\u62a5\u544a\u7a97\u3002");
		reportHeader = new BaijiuReportHeaderForm(root);
		button(rail, "\u9884\u89c8/\u6253\u5370\u62a5\u544a", e -> report(parent.getShell()));
		button(rail, "\u5bfc\u51fa\u7ed3\u679c CSV", e -> exportCsv(parent.getShell()));
		button(rail, "\u8bb8\u53ef / \u7248\u672c\u2026", e -> {
			BaijiuLicenseShell.open(parent.getShell());
			setStatus(BaijiuLicenseGate.statusLine());
		});
		addPageAction(rail);
		return page.chrome();
	}

	private Composite createSampleTab(Composite parent) {

		BaijiuPlantLayout.WorkbenchPage page = BaijiuPlantLayout.railTab(parent);
		Composite root = page.main();
		Composite rail = page.rail();

		chromatogramLabel = BaijiuPlantLayout.hint(root, "");
		BaijiuPlantLayout.hint(root, BaijiuTerms.GLOSSARY + " \u719f\u7ec3\u64cd\u4f5c\u5458\u53ef\u76f4\u63a5\u7528\u672c\u7a97\uff1b\u65b0\u64cd\u4f5c\u5458\u53ef\u8d70\u300c\u4e09\u6b65\u5411\u5bfc\u300d\u3002");

		Composite sampleGroup = BaijiuPlantLayout.group(root, "\u6837\u54c1\u4fe1\u606f", 1);
		Composite idRow = BaijiuPlantLayout.row(sampleGroup, 4);
		sampleNo = BaijiuPlantLayout.labeledText(idRow, "\u6837\u54c1\u7f16\u53f7", BaijiuPlantLayout.SAMPLE_ID);
		liquorName = BaijiuPlantLayout.labeledText(idRow, "\u9152\u540d", BaijiuPlantLayout.SAMPLE_NAME);
		Composite batchRow = BaijiuPlantLayout.row(sampleGroup, 4);
		batchNo = BaijiuPlantLayout.labeledText(batchRow, "\u6279\u53f7", BaijiuPlantLayout.SAMPLE_ID);
		aroma = BaijiuPlantLayout.labeledCombo(batchRow, "\u9999\u578b", labels(BaijiuAromaType.values()), BaijiuPlantLayout.AROMA);
		Composite abvRow = BaijiuPlantLayout.row(sampleGroup, 6);
		abv = BaijiuPlantLayout.labeledText(abvRow, "\u9152\u7cbe\u5ea6 %vol", BaijiuPlantLayout.ABV);
		analyst = BaijiuPlantLayout.labeledText(abvRow, "\u68c0\u6d4b\u4eba", BaijiuPlantLayout.PERSON);
		dateText = BaijiuPlantLayout.labeledText(abvRow, "\u68c0\u6d4b\u65e5\u671f", BaijiuPlantLayout.DATE);
		Composite rawRow = BaijiuPlantLayout.row(sampleGroup, 2);
		rawMaterial = BaijiuPlantLayout.labeledCombo(rawRow, "\u7532\u9187\u9650\u91cf\u539f\u6599", new String[] {BaijiuRawMaterial.GRAIN.getLabel(), BaijiuRawMaterial.OTHER.getLabel()}, BaijiuPlantLayout.SAMPLE_ID);
		BaijiuPlantLayout.hint(sampleGroup, "\u539f\u6599\u7c7b\u578b\u4ec5\u7528\u4e8e GB 2757 \u7532\u9187\u9650\u91cf\uff0c\u4e0e\u9999\u578b\u65e0\u5173\u3002\u9152\u7cbe\u5ea6\u4e3a\u624b\u5de5\u5f55\u5165\u3002");

		button(rail, "\u8bfb\u53d6\u5f53\u524d\u8c31\u56fe", e -> reloadChromatogram());
		button(rail, "\u63a8\u8350\u79ef\u5206", e -> recommendedIntegrate(parent.getShell()));
		button(rail, "\u7528\u5f53\u524d\u8c31\u56fe\u505a\u6821\u6b63", e -> calibrate(parent.getShell()));
		button(rail, "\u5b9a\u91cf\u5e76\u5199\u56de\u5cf0\u8868", e -> quantify(parent.getShell(), true, true));
		button(rail, "\u9884\u89c8/\u6253\u5370\u62a5\u544a", e -> report(parent.getShell()));
		button(rail, "\u5bfc\u51fa\u7ed3\u679c CSV", e -> exportCsv(parent.getShell()));
		button(rail, "\u8bb8\u53ef / \u7248\u672c\u2026", e -> {
			BaijiuLicenseShell.open(parent.getShell());
			setStatus(BaijiuLicenseGate.statusLine());
		});
		addPageAction(rail);
		BaijiuPlantLayout.hint(root, BaijiuLicenseGate.OPERATOR_HINT + " " + BaijiuCalibrationGate.OPERATOR_HINT + " \u5355\u70b9\u4ecd\u7528\u300c\u7528\u5f53\u524d\u8c31\u56fe\u505a\u6821\u6b63\u300d\uff1b\u7532\u9187+\u4e3b\u916f\u4e5f\u53ef\u5728\u300c\u591a\u70b9\u6821\u6b63\u300d\u9875\u8bb0 \u2265 3 \u70b9\u5e76\u62df\u5408 R\u00b2\u3002");

		Composite gbGroup = BaijiuPlantLayout.group(root, "GB 2757 \u7532\u9187\u5224\u5b9a", 1);
		gbVerdict = BaijiuPlantLayout.hint(gbGroup, "");
		gbMeasured = BaijiuPlantLayout.hint(gbGroup, "");
		gbConversion = BaijiuPlantLayout.hint(gbGroup, "");
		gbLimit = BaijiuPlantLayout.hint(gbGroup, "");
		gbSource = BaijiuPlantLayout.hint(gbGroup, "");
		clearGbPanel();

		resultTable = BaijiuPlantLayout.table(root, 148);
		String[] columns = {"\u7ec4\u5206", "\u671f\u671bRT", "\u5339\u914dRT", "\u5cf0\u9762\u79ef", "\u54cd\u5e94\u56e0\u5b50", "\u542b\u91cf g/L", "\u5185\u6807", "\u8d85\u9650", "\u5907\u6ce8"};
		int[] widths = {100, 70, 70, 80, 70, 80, 50, 64, 120};
		for(int i = 0; i < columns.length; i++) {
			BaijiuPlantLayout.column(resultTable, columns[i], widths[i]);
		}
		BaijiuPlantLayout.fillTrailingColumn(resultTable);
		return page.chrome();
	}

	private Composite createMethodTab(Composite parent) {

		BaijiuPlantLayout.WorkbenchPage page = BaijiuPlantLayout.railTab(parent);
		Composite root = page.main();
		Composite rail = page.rail();
		BaijiuPlantLayout.hint(root, "\u65b0\u65b9\u6cd5\u4ece\u7a7a\u767d\u7ec4\u5206\u8868\u5f00\u59cb\u3002\u53ef\u6dfb\u52a0\u3001\u5220\u9664\u548c\u4fee\u6539\u540d\u79f0\u3001\u4fdd\u7559\u65f6\u95f4\u3001\u7a97\u53e3\u548c\u662f\u5426\u5b9a\u91cf\u3002\u7a97\u53e3\u7528\u4e8e\u4fdd\u7559\u65f6\u95f4\u5b9a\u6027\u3002\u4fdd\u5b58\u4e3a *.bjm \u540e\uff0c\u91cd\u65b0\u6253\u5f00\u8f6f\u4ef6\u4ecd\u53ef\u52a0\u8f7d\u3002");

		Composite methodGroup = BaijiuPlantLayout.group(root, "FID \u65b9\u6cd5\u53c2\u6570", 1);
		methodName = BaijiuPlantLayout.labeledText(methodGroup, "\u65b9\u6cd5\u540d\u79f0", BaijiuPlantLayout.METHOD);
		columnSummary = BaijiuPlantLayout.labeledText(methodGroup, "\u8272\u8c31\u67f1", BaijiuPlantLayout.COLUMN_TEXT);
		ovenProgram = BaijiuPlantLayout.labeledWrap(methodGroup, "\u7a0b\u5e8f\u5347\u6e29", 1, 40);
		Composite methodShorts = BaijiuPlantLayout.row(methodGroup, 6);
		samplingHz = BaijiuPlantLayout.labeledText(methodShorts, "\u91c7\u6837 Hz", BaijiuPlantLayout.NUMERIC);
		runTimeMin = BaijiuPlantLayout.labeledText(methodShorts, "\u8dd1\u6837 min", BaijiuPlantLayout.NUMERIC);
		windowMin = BaijiuPlantLayout.labeledText(methodShorts, "RT \u7a97\u53e3 min", BaijiuPlantLayout.NUMERIC);
		Composite methodMeta = BaijiuPlantLayout.row(methodGroup, 4);
		istdName = BaijiuPlantLayout.labeledText(methodMeta, "\u5185\u6807\u540d\u79f0", BaijiuPlantLayout.ISTD_NAME);
		aromaTemplate = BaijiuPlantLayout.labeledCombo(methodMeta, "\u9999\u578b\u6a21\u677f", labels(BaijiuAromaType.values()), BaijiuPlantLayout.AROMA);

		Composite gasGroup = BaijiuPlantLayout.group(root, "\u6c14\u8def\uff08\u4ec5\u8bb0\u5f55\uff0c\u4e0d\u63a7\u5236\u4eea\u5668\uff09", 1);
		Composite gasRow = BaijiuPlantLayout.row(gasGroup, 4);
		carrierGas = BaijiuPlantLayout.labeledText(gasRow, "\u8f7d\u6c14", BaijiuPlantLayout.GAS);
		splitRatio = BaijiuPlantLayout.labeledText(gasRow, "\u5206\u6d41", BaijiuPlantLayout.GAS);
		Composite gasTemps = BaijiuPlantLayout.row(gasGroup, 4);
		injectorTemp = BaijiuPlantLayout.labeledText(gasTemps, "\u8fdb\u6837\u53e3 \u2103", BaijiuPlantLayout.NUMERIC);
		detectorTemp = BaijiuPlantLayout.labeledText(gasTemps, "\u68c0\u6d4b\u5668 \u2103", BaijiuPlantLayout.NUMERIC);
		carrierGas.setEditable(false);
		splitRatio.setEditable(false);
		injectorTemp.setEditable(false);
		detectorTemp.setEditable(false);
		BaijiuPlantLayout.hint(gasGroup, BaijiuCatalog.GAS_PATH_NOTE);

		Composite istdGroup = BaijiuPlantLayout.group(root, "\u5185\u6807\u6cd5\uff08\u4e0e\u6f14\u793a\u6df7\u6807\u7ea6\u5b9a\u4e00\u81f4\uff09", 1);
		Composite istdRow = BaijiuPlantLayout.row(istdGroup, 6);
		istdStock = BaijiuPlantLayout.labeledText(istdRow, "\u5185\u6807\u8d2e\u5907\u6db2 g/L", BaijiuPlantLayout.NUMERIC);
		sampleMl = BaijiuPlantLayout.labeledText(istdRow, "\u6837\u54c1\u4f53\u79ef mL", BaijiuPlantLayout.ABV);
		istdMl = BaijiuPlantLayout.labeledText(istdRow, "\u5185\u6807\u4f53\u79ef mL", BaijiuPlantLayout.ABV);
		mixIstd = BaijiuPlantLayout.labeledText(istdGroup, "\u6df7\u6807\u5185\u6807\u6d53\u5ea6 g/L", BaijiuPlantLayout.NUMERIC);
		injectedIstd = BaijiuPlantLayout.hint(istdGroup, "");
		istdStock.addModifyListener(e -> updateInjectedLabel());
		sampleMl.addModifyListener(e -> updateInjectedLabel());
		istdMl.addModifyListener(e -> updateInjectedLabel());

		Composite limits = BaijiuPlantLayout.row(root, 4);
		grainLimit = BaijiuPlantLayout.labeledText(limits, "\u7cae\u8c37\u7532\u9187\u9650\u91cf g/L\uff08100%vol\uff09", BaijiuPlantLayout.NUMERIC);
		otherLimit = BaijiuPlantLayout.labeledText(limits, "\u5176\u4ed6\u539f\u6599\u9650\u91cf g/L\uff08100%vol\uff09", BaijiuPlantLayout.NUMERIC);
		button(rail, "\u6dfb\u52a0\u7ec4\u5206", e -> addComponentRow());
		button(rail, "\u5220\u9664\u7ec4\u5206", e -> removeComponentRow(parent.getShell()));
		button(rail, "\u65b0\u5efa\u65b9\u6cd5", e -> newBlankMethod());
		button(rail, "\u4fdd\u5b58\u65b9\u6cd5", e -> saveMethod(parent.getShell()));
		button(rail, "\u52a0\u8f7d\u65b9\u6cd5", e -> loadPlantMethod(parent.getShell()));
		button(rail, "\u53e6\u5b58\u65b9\u6cd5", e -> savePlantMethod(parent.getShell()));
		button(rail, "\u52a0\u8f7d\u793a\u4f8b\u65b9\u6cd5", e -> restoreDefaultPackage(parent.getShell()));

		methodTable = BaijiuPlantLayout.table(root, 220);
		String[] columns = {"\u7ec4\u5206", "\u5382\u5546RT", "\u672c\u673aRT", "\u7a97\u53e3", BaijiuTerms.QUANTIFY, BaijiuTerms.METHANOL_JUDGMENT, "\u6df7\u6807 g/L", "RF", "\u8bf4\u660e"};
		int[] widths = {100, 72, 72, 64, 64, 88, 80, 64, 140};
		for(int i = 0; i < columns.length; i++) {
			BaijiuPlantLayout.column(methodTable, columns[i], widths[i]);
		}
		BaijiuPlantLayout.fillTrailingColumn(methodTable);
		methodTable.addListener(SWT.Selection, e -> loadSelectedCompound());

		Composite editor = BaijiuPlantLayout.row(root, 6);
		editName = BaijiuPlantLayout.labeledText(editor, "\u7ec4\u5206\u540d", BaijiuPlantLayout.COMPOUND_NAME);
		editRt = BaijiuPlantLayout.labeledText(editor, "\u672c\u673aRT", BaijiuPlantLayout.NUMERIC);
		editWindow = BaijiuPlantLayout.labeledText(editor, "\u7a97\u53e3", BaijiuPlantLayout.NUMERIC);
		Composite editorFlags = BaijiuPlantLayout.row(root, 6);
		editMix = BaijiuPlantLayout.labeledText(editorFlags, "\u6df7\u6807 g/L", BaijiuPlantLayout.NUMERIC);
		editRf = BaijiuPlantLayout.labeledText(editorFlags, "RF", BaijiuPlantLayout.NUMERIC);
		editQuantify = labeledCheck(editorFlags, BaijiuTerms.QUANTIFY);
		editGb2757 = labeledCheck(editorFlags, BaijiuTerms.METHANOL_JUDGMENT);
		BaijiuPlantLayout.railGap(rail);
		button(rail, "\u5e94\u7528\u9009\u4e2d\u884c", e -> applyCompoundEdit());
		addPageAction(rail);
		BaijiuPlantLayout.hint(root, "\u52fe\u9009\u300c" + BaijiuTerms.QUANTIFY + "\u300d\u624d\u5199\u542b\u91cf\uff1b\u5185\u6807\u56fa\u5b9a\u4e0d\u5b9a\u91cf\u3002\u300c" + BaijiuTerms.METHANOL_JUDGMENT + "\u300d\u6700\u591a\u4e00\u4e2a\uff0c\u9ed8\u8ba4\u4e3a\u76ee\u5f55\u7532\u9187\u3002\u70b9\u300c\u5e94\u7528\u9009\u4e2d\u884c\u300d\u540e\u53ef\u300c\u4fdd\u5b58\u65b9\u6cd5\u300d\u6216\u300c\u53e6\u5b58\u5382\u65b9\u6cd5\u300d\u3002");
		return page.chrome();
	}

	private Composite createMatchTab(Composite parent) {

		BaijiuPlantLayout.WorkbenchPage page = BaijiuPlantLayout.railTab(parent);
		Composite root = page.main();
		Composite rail = page.rail();
		BaijiuPlantLayout.hint(root, "\u4e0a\u8868\u4e3a\u671f\u671b\u7ec4\u5206\u7684\u5339\u914d\u7ed3\u679c\uff1b\u4e0b\u8868\u4e3a\u672a\u5339\u914d\u5cf0\u3002\u53ef\u5c06\u672a\u5339\u914d\u5cf0\u6307\u5b9a\u7ed9\u7ec4\u5206\uff0c\u6216\u4fee\u6539\u5cf0\u8d77\u6b62\u65f6\u95f4\u540e\u7acb\u5373\u91cd\u7b97\u5b9a\u91cf\u3002");
		button(rail, "\u5b9a\u91cf\u5e76\u5199\u56de\u5cf0\u8868", e -> quantify(parent.getShell(), true, true));

		matchTable = BaijiuPlantLayout.table(root, 160);
		String[] matchColumns = {"\u671f\u671b\u7ec4\u5206", "\u671f\u671bRT", "\u5339\u914dRT", "\u9762\u79ef", "\u5185\u6807", "\u72b6\u6001"};
		int[] matchWidths = {120, 72, 72, 80, 56, 120};
		for(int i = 0; i < matchColumns.length; i++) {
			BaijiuPlantLayout.column(matchTable, matchColumns[i], matchWidths[i]);
		}
		BaijiuPlantLayout.fillTrailingColumn(matchTable);
		matchTable.addListener(SWT.Selection, e -> loadSelectedMatchedPeak());

		Composite bounds = BaijiuPlantLayout.row(root, 4);
		peakStart = BaijiuPlantLayout.labeledText(bounds, "\u5cf0\u8d77\u70b9 min", BaijiuPlantLayout.NUMERIC);
		peakStop = BaijiuPlantLayout.labeledText(bounds, "\u5cf0\u7ec8\u70b9 min", BaijiuPlantLayout.NUMERIC);
		button(rail, "\u5e94\u7528\u8fb9\u754c\u5e76\u91cd\u7b97", e -> applyPeakBounds(parent.getShell()));

		Label unmatchedLabel = new Label(root, SWT.NONE);
		unmatchedLabel.setText("\u672a\u5339\u914d\u5cf0");
		unmatchedTable = BaijiuPlantLayout.table(root, 112);
		String[] unmatchedColumns = {"RT min", "\u9762\u79ef"};
		int[] unmatchedWidths = {88, 100};
		for(int i = 0; i < unmatchedColumns.length; i++) {
			BaijiuPlantLayout.column(unmatchedTable, unmatchedColumns[i], unmatchedWidths[i]);
		}
		BaijiuPlantLayout.fillTrailingColumn(unmatchedTable);
		unmatchedTable.addListener(SWT.Selection, e -> loadSelectedUnmatchedPeak());

		Composite assign = BaijiuPlantLayout.row(root, 2);
		assignCompound = BaijiuPlantLayout.labeledCombo(assign, "\u6307\u5b9a\u7ed9\u7ec4\u5206", compoundLabels(), BaijiuPlantLayout.SAMPLE_NAME);
		button(rail, "\u6307\u5b9a\u9009\u4e2d\u672a\u5339\u914d\u5cf0", e -> assignUnmatched(parent.getShell()));
		button(rail, "\u5237\u65b0\u5339\u914d", e -> {
			if(!collectAll()) {
			return;
		}
			fillMatchTables();
			recalculateQuiet();
		});
		addPageAction(rail);
		return page.chrome();
	}

	private Composite createMultipointTab(Composite parent) {

		BaijiuPlantLayout.WorkbenchPage page = BaijiuPlantLayout.railTab(parent);
		Composite root = page.main();
		Composite rail = page.rail();
		BaijiuPlantLayout.hint(root, "\u591a\u70b9\u6df7\u6807\u6821\u6b63\uff08\u8bd5\u70b9 P1\uff09\uff1a\u7532\u9187\u3001\u4e59\u9178\u4e59\u916f\u3001\u4e73\u9178\u4e59\u916f\u3001\u5df1\u9178\u4e59\u916f\u3002\u6bcf\u9488\u58f0\u660e\u6df7\u6807\u500d\u6570\uff08\u76f8\u5bf9\u65b9\u6cd5\u6df7\u6807 g/L\uff09\uff0c\u4ece\u5f53\u524d\u8c31\u56fe\u52a0\u70b9\uff1b\u2265 3 \u70b9\u540e\u300c\u62df\u5408\u300d\u7ebf\u6027\u66f2\u7ebf\u5e76\u663e\u793a\u659c\u7387/\u622a\u8ddd/R\u00b2\u3002\u6709\u6548 RF \u5199\u5165\u65e2\u6709 RF \u8868\uff0c\u5b9a\u91cf\u4e0e\u95e8\u95ea\u4e0d\u53d8\u3002\u5176\u4f59\u7ec4\u5206\u4ecd\u7528\u300c\u7528\u5f53\u524d\u8c31\u56fe\u505a\u6821\u6b63\u300d\u5355\u70b9 RF\u3002\u79bb\u7ebf\u6f14\u793a\u53ef\u7528\u540c\u4e00\u5f20 mix-15plus-istd.ocb\uff0c\u52fe\u9009\u6309\u500d\u6570\u7f29\u653e\u5f85\u6d4b\u5cf0\u9762\u79ef\u6216\u76f4\u63a5\u300c\u6f14\u793a\u4e09\u70b9\u300d\uff08 0.5 / 1.0 / 1.5\uff09\u3002\u8be6\u89c1 docs/GCWS-MULTIPOINT.md\u3002");

		Composite level = BaijiuPlantLayout.row(root, 6);
		mixScale = BaijiuPlantLayout.labeledText(level, "\u672c\u9488\u6df7\u6807\u500d\u6570", BaijiuPlantLayout.NUMERIC);
		mixScale.setText("1.0");
		mixLevelHint = BaijiuPlantLayout.hint(level, "", 4);
		mixScale.addModifyListener(e -> updateMixLevelHint());
		scaleAreas = new Button(root, SWT.CHECK);
		scaleAreas.setText("\u79bb\u7ebf\u6f14\u793a\uff1a\u6309\u500d\u6570\u7f29\u653e\u5f85\u6d4b\u5cf0\u9762\u79ef\uff08\u5185\u6807\u4e0d\u53d8\uff09");
		scaleAreas.setLayoutData(BaijiuPlantLayout.wrapHint());
		updateMixLevelHint();

		button(rail, "\u4ece\u5f53\u524d\u8c31\u56fe\u6dfb\u52a0\u6821\u6b63\u70b9", e -> addCalibrationPoint(parent.getShell()));
		button(rail, "\u6f14\u793a\u4e09\u70b9\uff080.5/1.0/1.5\uff09", e -> addDemoCalibrationPoints(parent.getShell()));
		button(rail, "\u66f4\u65b0\u9009\u4e2d\u70b9\u6d53\u5ea6", e -> updateSelectedPointScale(parent.getShell()));
		button(rail, "\u5220\u9664\u9009\u4e2d\u70b9", e -> removeSelectedPoint(parent.getShell()));
		button(rail, "\u6e05\u7a7a\u6821\u6b63\u70b9", e -> clearCalibrationPoints(parent.getShell()));
		button(rail, "\u62df\u5408", e -> fitMultipoint(parent.getShell()));
		addPageAction(rail);

		pointTable = BaijiuPlantLayout.table(root, 132);
		String[] pointColumns = {"#", "\u6807\u7b7e", "\u6765\u6e90", "\u500d\u6570", "\u7532\u9187 g/L", "\u7532\u9187 \u9762\u79ef\u6bd4", "\u4e59\u9178\u4e59\u916f", "\u4e73\u9178\u4e59\u916f", "\u5df1\u9178\u4e59\u916f"};
		int[] pointWidths = {36, 56, 160, 56, 76, 88, 80, 80, 88};
		for(int i = 0; i < pointColumns.length; i++) {
			BaijiuPlantLayout.column(pointTable, pointColumns[i], pointWidths[i]);
		}
		BaijiuPlantLayout.fillTrailingColumn(pointTable);

		fitTable = BaijiuPlantLayout.table(root, 112);
		String[] fitColumns = {"\u7ec4\u5206", "n", "\u659c\u7387", "\u622a\u8ddd", "R\u00b2", "\u6709\u6548 RF", "\u63d0\u793a"};
		int[] fitWidths = {100, 36, 72, 72, 64, 80, 160};
		for(int i = 0; i < fitColumns.length; i++) {
			BaijiuPlantLayout.column(fitTable, fitColumns[i], fitWidths[i]);
		}
		BaijiuPlantLayout.fillTrailingColumn(fitTable);

		multipointStatus = BaijiuPlantLayout.hint(root, "x = \u542b\u91cf g/L\uff0c y = A\u5f85\u6d4b / A\u5185\u6807\u3002R\u00b2 < 0.99 \u4ec5\u63d0\u793a\uff0c\u4e0d\u963b\u6b62\u95e8\u95ea\u3002");
		return page.chrome();
	}

	/**
	 * Page-level save / close, previously a full-width row under the tabs.
	 * Embedded plant pages keep the quiet save; the modal shell still closes.
	 */
	private void addPageAction(Composite rail) {

		BaijiuPlantLayout.railGap(rail);
		if(dialogChrome) {
			button(rail, "\u5173\u95ed", e -> {
				if(!collectAll()) {
			return;
		}
				BaijiuPreferences.saveMethod(settings);
				BaijiuPreferences.saveSampleDefaults(readSample());
				rail.getShell().close();
			});
			return;
		}
		button(rail, "\u4fdd\u5b58\u65b9\u6cd5", e -> {
			if(!collectAll()) {
			return;
		}
			BaijiuPreferences.saveMethod(settings);
			BaijiuPreferences.saveSampleDefaults(readSample());
			setStatus("\u5df2\u4fdd\u5b58\u65b9\u6cd5\u4e0e\u6837\u54c1\u9ed8\u8ba4\u3002");
		});
	}

	private void loadFields() {

		BaijiuSampleInfo sample = chromatogram() == null ? new BaijiuSampleInfo() : BaijiuSampleInfo.from(chromatogram());
		BaijiuPreferences.loadSampleDefaults(sample);
		if(sample.getAromaType() == null) {
			sample.setAromaType(settings.getAromaTemplate());
		}
		methodName.setText(settings.getMethodName());
		columnSummary.setText(settings.getColumnSummary());
		ovenProgram.setText(settings.getOvenProgram());
		samplingHz.setText(format(settings.getSamplingRateHz(), 1));
		runTimeMin.setText(format(settings.getRunTimeMin(), 1));
		istdName.setText(settings.getIstdName());
		aromaTemplate.select(settings.getAromaTemplate().ordinal());
		carrierGas.setText(settings.getCarrierGas());
		splitRatio.setText(settings.getSplitRatio());
		injectorTemp.setText(settings.getInjectorTempC());
		detectorTemp.setText(settings.getDetectorTempC());
		sampleNo.setText(sample.getSampleNo());
		liquorName.setText(sample.getLiquorName());
		batchNo.setText(sample.getBatchNo());
		aroma.select(sample.getAromaType().ordinal());
		abv.setText(sample.getAbvPercent() > 0.0d ? format(sample.getAbvPercent(), 2) : "");
		analyst.setText(sample.getAnalyst());
		dateText.setText(sample.getDateText());
		rawMaterial.select(sample.getRawMaterial().ordinal());
		istdStock.setText(format(settings.getIstdStockGramsPerLiter(), 2));
		mixIstd.setText(format(settings.getMixIstdGramsPerLiter(), 4));
		sampleMl.setText(format(settings.getSampleVolumeMl(), 3));
		istdMl.setText(format(settings.getIstdVolumeMl(), 3));
		windowMin.setText(format(settings.getDefaultWindowMin(), 3));
		grainLimit.setText(Double.isNaN(settings.getGb2757GrainLimit100VolGL()) ? "" : format(settings.getGb2757GrainLimit100VolGL(), 2));
		otherLimit.setText(Double.isNaN(settings.getGb2757OtherLimit100VolGL()) ? "" : format(settings.getGb2757OtherLimit100VolGL(), 2));
		if(reportHeader != null && (BaijiuPreferences.loadReportHeader().getTester().isEmpty()) && !sample.getAnalyst().isEmpty()) {
			BaijiuReportHeader header = BaijiuPreferences.loadReportHeader();
			header.setTester(sample.getAnalyst());
			reportHeader.load(header);
		}
	}

	private void reloadChromatogram() {

		syncHostChromatogram();
		refreshChromatogramLabel();
		if(chromatogram() != null) {
			BaijiuSampleInfo fromChrom = BaijiuSampleInfo.from(chromatogram());
			if(!fromChrom.getSampleNo().isEmpty()) {
				sampleNo.setText(fromChrom.getSampleNo());
			}
			if(!fromChrom.getLiquorName().isEmpty()) {
				liquorName.setText(fromChrom.getLiquorName());
			}
			if(!fromChrom.getBatchNo().isEmpty()) {
				batchNo.setText(fromChrom.getBatchNo());
			}
			if(!fromChrom.getAnalyst().isEmpty()) {
				analyst.setText(fromChrom.getAnalyst());
			}
			fillMatchTables();
			setStatus("\u5df2\u8bfb\u53d6\u5f53\u524d\u8272\u8c31\u56fe\u3002\u5cf0\u6570\uff1a" + chromatogram().getPeaks().size());
		} else {
			setStatus("\u6ca1\u6709\u5f53\u524d\u8272\u8c31\u56fe\u3002");
		}
	}

	private void recommendedIntegrate(Shell shell) {

		if(!collectAll()) {
			return;
		}
		reloadChromatogram();
		String message = BaijiuRecommendedIntegration.integrate(chromatogramSelection);
		BaijiuAnalysisEngine.refreshSelection(chromatogramSelection);
		refreshChromatogramLabel();
		fillMatchTables();
		recalculateQuiet();
		if(message.contains("\u5931\u8d25") || message.startsWith("\u6ca1\u6709") || message.startsWith("\u5f53\u524d") || message.startsWith("\u672a\u68c0")) {
			warn(shell, message);
		} else {
			setStatus(message);
		}
		setStatus(message);
	}

	private void calibrate(Shell shell) {

		if(!collectAll()) {
			return;
		}
		String message = BaijiuAnalysisEngine.calibrate(chromatogram(), settings);
		BaijiuPreferences.saveMethod(settings);
		fillMethodTable();
		fillMatchTables();
		fillMultipointTables();
		recalculateQuiet();
		setStatus(message);
		setStatus(message);
	}

	private void addCalibrationPoint(Shell shell) {

		if(!collectAll()) {
			return;
		}
		double scale = parse(mixScale.getText(), 1.0d);
		boolean demoScale = scaleAreas != null && !scaleAreas.isDisposed() && scaleAreas.getSelection();
		String message = BaijiuMultipointCalibration.addPoint(chromatogram(), settings, scale, BaijiuMultipointCalibration.formatScaleLabel(scale), demoScale);
		BaijiuPreferences.saveMethod(settings);
		fillMultipointTables();
		if(message.contains("\u5df2\u6dfb\u52a0") || message.contains("Added calibration point")) {
			setStatus(message);
		} else {
			warn(shell, message);
		}
		setStatus(message);
	}

	private void addDemoCalibrationPoints(Shell shell) {

		if(!collectAll()) {
			return;
		}
		String message = BaijiuMultipointCalibration.addDemoPoints(chromatogram(), settings);
		BaijiuPreferences.saveMethod(settings);
		fillMethodTable();
		fillMultipointTables();
		recalculateQuiet();
		if(message.contains("\u5df2\u62df\u5408") || message.contains("Fitted")) {
			setStatus(message);
		} else {
			warn(shell, message);
		}
		setStatus(message);
	}

	private void updateSelectedPointScale(Shell shell) {

		if(!collectAll()) {
			return;
		}
		int index = pointTable == null || pointTable.isDisposed() ? -1 : pointTable.getSelectionIndex();
		double scale = parse(mixScale.getText(), 1.0d);
		String message = BaijiuMultipointCalibration.applyMixScale(settings, index, scale);
		BaijiuPreferences.saveMethod(settings);
		fillMultipointTables();
		if(index < 0) {
			warn(shell, message);
		} else {
			setStatus(message);
		}
		setStatus(message);
	}

	private void removeSelectedPoint(Shell shell) {

		int index = pointTable == null || pointTable.isDisposed() ? -1 : pointTable.getSelectionIndex();
		String message = BaijiuMultipointCalibration.removePoint(settings, index);
		BaijiuPreferences.saveMethod(settings);
		fillMultipointTables();
		if(index < 0) {
			warn(shell, message);
		} else {
			setStatus(message);
		}
	}

	private void clearCalibrationPoints(Shell shell) {

		MessageBox confirm = new MessageBox(shell, SWT.ICON_WARNING | SWT.OK | SWT.CANCEL);
		confirm.setText("\u7ed3\u679c");
		confirm.setMessage("\u6e05\u7a7a\u591a\u70b9\u6821\u6b63\u70b9\u3001\u62df\u5408\u7ed3\u679c\u4e0e\u5df2\u5199\u5165\u7684 RF\uff0c\u9700\u8981\u91cd\u65b0\u6821\u6b63\u3002\nClear multi-point rows, fit results and stored RF. Calibration is required again.");
		if(confirm.open() != SWT.OK) {
			return;
		}
		settings.clearCalibrationTable();
		settings.getResponseFactors().clear();
		BaijiuPreferences.saveMethod(settings);
		fillMethodTable();
		fillMultipointTables();
		recalculateQuiet();
		setStatus("\u5df2\u6e05\u7a7a\u591a\u70b9\u6821\u6b63\u70b9\u4e0e RF\uff0c\u65e7\u6821\u6b63\u5df2\u5931\u6548\u3002");
	}

	private void fitMultipoint(Shell shell) {

		if(!collectAll()) {
			return;
		}
		String message = BaijiuMultipointCalibration.fit(settings);
		BaijiuPreferences.saveMethod(settings);
		fillMethodTable();
		fillMultipointTables();
		recalculateQuiet();
		if(message.contains("\u5df2\u62df\u5408") || message.contains("Fitted")) {
			setStatus(message);
		} else {
			warn(shell, message);
		}
		setStatus(message);
	}

	private void fillMultipointTables() {

		if(pointTable == null || pointTable.isDisposed()) {
			return;
		}
		int selected = pointTable.getSelectionIndex();
		pointTable.removeAll();
		int i = 0;
		for(BaijiuCalibrationPoint point : settings.getCalibrationPoints()) {
			TableItem item = new TableItem(pointTable, SWT.NONE);
			item.setText(0, Integer.toString(i + 1));
			item.setText(1, point.getLabel());
			item.setText(2, point.getSource());
			item.setText(3, format(point.getMixScale(), 3));
			item.setText(4, formatFinite(point.concentrationGL(BaijiuCatalog.METHANOL_ID), 4));
			item.setText(5, formatFinite(point.areaRatio(BaijiuCatalog.METHANOL_ID), 4));
			item.setText(6, formatFinite(point.areaRatio("ethyl_acetate"), 4));
			item.setText(7, formatFinite(point.areaRatio("ethyl_lactate"), 4));
			item.setText(8, formatFinite(point.areaRatio("ethyl_hexanoate"), 4));
			i++;
		}
		if(selected >= 0 && selected < pointTable.getItemCount()) {
			pointTable.setSelection(selected);
		}
		fitTable.removeAll();
		boolean anySoft = false;
		for(BaijiuCompound compound : BaijiuMultipointCalibration.pilotCompounds()) {
			TableItem item = new TableItem(fitTable, SWT.NONE);
			item.setText(0, settings.displayName(compound));
			BaijiuLinearFit fit = settings.getCalibrationFits().get(compound.getId());
			if(fit == null || !fit.isValid()) {
				item.setText(1, Integer.toString(countPointRatios(compound.getId())));
				item.setText(2, "-");
				item.setText(3, "-");
				item.setText(4, "-");
				item.setText(5, "-");
				item.setText(6, countPointRatios(compound.getId()) < BaijiuLinearFit.MIN_POINTS ? "\u4e0d\u8db3 3 \u70b9" : "\u5c1a\u672a\u62df\u5408");
				continue;
			}
			item.setText(1, Integer.toString(fit.getN()));
			item.setText(2, format(fit.getSlope(), 6));
			item.setText(3, format(fit.getIntercept(), 6));
			item.setText(4, format(fit.getRSquared(), 6));
			item.setText(5, format(fit.getEffectiveRf(), 4));
			if(fit.isR2SoftWarn()) {
				anySoft = true;
				item.setText(6, "R\u00b2 < 0.99\uff08\u4ec5\u63d0\u793a\uff09");
			} else {
				item.setText(6, "");
			}
		}
		if(multipointStatus != null && !multipointStatus.isDisposed()) {
			String head = "x = \u542b\u91cf g/L\uff0c y = A\u5f85\u6d4b / A\u5185\u6807\u3002\u5df2\u8bb0 " + settings.getCalibrationPoints().size() + " \u70b9\u3002";
			if(anySoft) {
				head += " \u6709\u7ec4\u5206 R\u00b2 < 0.99\uff08\u8f6f\u63d0\u793a\uff0c\u4e0d\u963b\u6b62\u5b9a\u91cf\uff09\u3002";
			}
			multipointStatus.setText(head);
		}
		updateMixLevelHint();
		BaijiuPlantLayout.fitColumns(pointTable);
		BaijiuPlantLayout.fitColumns(fitTable);
	}

	private int countPointRatios(String compoundId) {

		int n = 0;
		for(BaijiuCalibrationPoint point : settings.getCalibrationPoints()) {
			if(point.hasRatio(compoundId)) {
				n++;
			}
		}
		return n;
	}

	private void updateMixLevelHint() {

		if(mixLevelHint == null || mixLevelHint.isDisposed()) {
			return;
		}
		try {
			double scale = parse(mixScale == null || mixScale.isDisposed() ? "1" : mixScale.getText());
			BaijiuCompound methanol = BaijiuCatalog.byId(BaijiuCatalog.METHANOL_ID);
			double grams = settings.mixGramsPerLiter(methanol) * scale;
			mixLevelHint.setText("\u672c\u9488\u7532\u9187\u7ea6 " + format(grams, 4) + " g/L\uff08\u65b9\u6cd5\u6df7\u6807 \u00d7 \u500d\u6570\uff09");
		} catch(IllegalArgumentException e) {
			mixLevelHint.setText("\u672c\u9488\u7532\u9187\uff1a--\uff08\u8bf7\u8f93\u5165\u6709\u6548\u6df7\u6807\u500d\u6570\uff09");
		}
	}

	private static String formatFinite(double value, int decimals) {

		if(!Double.isFinite(value)) {
			return "-";
		}
		return format(value, decimals);
	}

	private void quantify(Shell shell, boolean dialogOnError, boolean writeBack) {

		if(!collectAll()) {
			return;
		}
		String licenseBlock = BaijiuLicenseGate.blockingMessage();
		if(licenseBlock != null) {
			if(dialogOnError) {
				warn(shell, licenseBlock);
			}
			setStatus(licenseBlock);
			return;
		}
		BaijiuSampleInfo sample = readSample();
		if(sample.hasBlockingErrors()) {
			String message = String.join("\n", sample.validate());
			if(dialogOnError) {
				warn(shell, message);
			}
			setStatus(message);
			return;
		}
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(chromatogram(), sample, settings);
		fillResultTable(result);
		fillMatchTables();
		if(!result.isSuccess()) {
			clearGbPanel();
			if(dialogOnError) {
				warn(shell, result.getMessage());
			}
			setStatus(result.getMessage());
			return;
		}
		if(writeBack) {
			BaijiuAnalysisEngine.applyToChromatogram(chromatogram(), result, sample);
			BaijiuAnalysisEngine.refreshSelection(chromatogramSelection);
			BaijiuPreferences.saveMethod(settings);
			BaijiuPreferences.saveSampleDefaults(sample);
		}
		showGb(shell, result.getGb2757Result());
		String statusText = result.getMessage() + (result.getWarnings().isEmpty() ? "" : " " + String.join("\u3001", result.getWarnings()));
		setStatus(statusText);
	}

	private void recalculateQuiet() {

		if(chromatogram() == null || chromatogram().getPeaks() == null || chromatogram().getPeaks().isEmpty()) {
			fillMatchTables();
			return;
		}
		if(BaijiuLicenseGate.blockingMessage() != null) {
			fillMatchTables();
			return;
		}
		if(resultTable == null || resultTable.isDisposed()) {
			return;
		}
		quantify(resultTable.getShell(), false, false);
	}

	private void report(Shell shell) {

		if(BaijiuLicenseShell.blockQuantify(shell)) {
			return;
		}
		if(!collectAll()) {
			return;
		}
		BaijiuSampleInfo sample = readSample();
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(chromatogram(), sample, settings);
		fillResultTable(result);
		showGb(shell, result.getGb2757Result());
		if(!result.isSuccess()) {
			warn(shell, result.getMessage());
			return;
		}
		BaijiuReportShell.open(shell, sample, settings, result, reportHeader == null ? BaijiuPreferences.loadReportHeader() : reportHeader.save());
	}

	private void exportCsv(Shell shell) {

		if(BaijiuLicenseShell.blockQuantify(shell)) {
			return;
		}
		if(!collectAll()) {
			return;
		}
		BaijiuSampleInfo sample = readSample();
		BaijiuAnalysisResult result = BaijiuAnalysisEngine.quantify(chromatogram(), sample, settings);
		fillResultTable(result);
		showGb(shell, result.getGb2757Result());
		if(!result.isSuccess()) {
			warn(shell, result.getMessage());
			return;
		}
		FileDialog dialog = new FileDialog(shell, SWT.SAVE);
		dialog.setFilterExtensions(new String[] {"*.csv"});
		dialog.setFileName("baijiu-results.csv");
		dialog.setOverwrite(true);
		String path = dialog.open();
		if(path == null || path.isEmpty()) {
			return;
		}
		try {
			BaijiuReportExport.writeExcelCsv(Path.of(path), sample, settings, result);
			setStatus("\u5df2\u5bfc\u51fa\uff08Excel \u53ef\u76f4\u63a5\u6253\u5f00\uff09\uff1a" + path);
		} catch(Exception e) {
			warn(shell, "\u5bfc\u51fa\u5931\u8d25\uff1a" + e.getMessage());
		}
	}

	private void showGb(Shell shell, Gb2757Result gb) {

		if(gbVerdict == null || gbVerdict.isDisposed()) {
			return;
		}
		if(gb == null) {
			clearGbPanel();
			return;
		}
		gbVerdict.setText(gb.getStandardLabel() + " \u5224\u5b9a\uff1a" + gb.getVerdictLabel() + "    " + gb.getSummary());
		Color color = shell.getDisplay().getSystemColor(!gb.isJudged() ? SWT.COLOR_DARK_YELLOW : (gb.isPassed() ? SWT.COLOR_DARK_GREEN : SWT.COLOR_RED));
		gbVerdict.setForeground(color);
		gbMeasured.setText("\u6d4b\u5f97\u7532\u9187\uff1a" + (!gb.isJudged() ? "\u2014" : (gb.isMethanolDetected() ? format(gb.getMethanolMeasuredGL(), 4) + " g/L" : "\u672a\u68c0\u51fa")));
		gbConversion.setText(gb.getConversionExplanation());
		gbLimit.setText("\u6298\u7b97 100%vol\uff1a" + (gb.isJudged() && gb.isMethanolDetected() ? format(gb.getMethanol100GL(), 4) + " g/L" : "-") + "    \u9650\u91cf\uff1a" + (Double.isNaN(gb.getLimit100GL()) ? "-" : format(gb.getLimit100GL(), 4) + " g/L\uff08100%vol\uff09"));
		gbSource.setText(gb.getLimitSource());
	}

	private void clearGbPanel() {

		if(gbVerdict == null || gbVerdict.isDisposed()) {
			return;
		}
		gbVerdict.setText("GB 2757\uff1a\u5c1a\u672a\u5224\u5b9a");
		gbMeasured.setText("\u6d4b\u5f97\u7532\u9187\uff1a\u2014");
		gbConversion.setText("\u6298\u7b97\u516c\u5f0f\uff1a\u6d4b\u5f97\u7532\u9187(g/L) \u00d7 100 / \u9152\u7cbe\u5ea6(%vol)");
		gbLimit.setText("\u9650\u91cf\u6765\u81ea\u5382\u65b9\u6cd5/\u504f\u597d\u8bbe\u7f6e\uff0c\u4e0d\u5199\u6b7b\u5728\u5224\u5b9a\u903b\u8f91\u4e2d\u3002");
		gbSource.setText("");
	}

	private void addComponentRow() {

		int index = settings.components().size() + 1;
		settings.addComponent("\u7ec4\u5206" + index, 1.0d, settings.getDefaultWindowMin(), true);
		fillMethodTable();
		fillMatchTables();
		int last = methodTable.getItemCount() - 1;
		if(last >= 0) {
			methodTable.setSelection(last);
			loadSelectedCompound();
		}
		setStatus("\u5df2\u6dfb\u52a0\u7ec4\u5206\u3002\u586b\u5199\u540d\u79f0\u3001\u4fdd\u7559\u65f6\u95f4\u548c\u7a97\u53e3\u540e\u70b9\u300c\u5e94\u7528\u9009\u4e2d\u884c\u300d\uff0c\u518d\u4fdd\u5b58\u65b9\u6cd5\u3002");
	}

	private void removeComponentRow(Shell shell) {

		if(selectedCompound == null) {
			warn(shell, "\u8bf7\u5148\u5728\u7ec4\u5206\u8868\u4e2d\u9009\u62e9\u4e00\u884c\u3002");
			return;
		}
		String name = settings.displayName(selectedCompound);
		settings.removeComponent(selectedCompound.getId());
		selectedCompound = null;
		fillMethodTable();
		fillMatchTables();
		setStatus("\u5df2\u5220\u9664 " + name + "\u3002");
	}

	private void newBlankMethod() {

		settings.replaceWith(BaijiuMethodSettings.blank());
		BaijiuPreferences.saveMethod(settings);
		loadFields();
		fillMethodTable();
		fillMatchTables();
		fillMultipointTables();
		updateInjectedLabel();
		fillResultTable(null);
		clearGbPanel();
		setStatus("\u5df2\u65b0\u5efa\u7a7a\u767d\u65b9\u6cd5\u3002\u6dfb\u52a0\u7ec4\u5206\u540e\u4fdd\u5b58\uff0c\u91cd\u65b0\u6253\u5f00\u8f6f\u4ef6\u4ecd\u53ef\u52a0\u8f7d\u3002");
	}

	private void saveMethod(Shell shell) {

		if(!collectAll()) {
			return;
		}
		BaijiuPreferences.saveMethod(settings);
		BaijiuPreferences.saveSampleDefaults(readSample());
		setStatus("\u65b9\u6cd5\u53c2\u6570\u5df2\u4fdd\u5b58\u3002");
	}

	private void savePlantMethod(Shell shell) {

		if(!collectAll()) {
			return;
		}
		FileDialog dialog = new FileDialog(shell, SWT.SAVE);
		dialog.setFilterExtensions(new String[] {BaijiuMethodIO.FILE_EXTENSION, "*.properties"});
		dialog.setFileName(settings.getMethodName() + ".bjm");
		dialog.setOverwrite(true);
		String path = dialog.open();
		if(path == null || path.isEmpty()) {
			return;
		}
		try {
			BaijiuMethodIO.save(Path.of(path), settings);
			BaijiuPreferences.saveMethod(settings);
			setStatus("\u5df2\u53e6\u5b58\u65b9\u6cd5\uff1a" + path);
		} catch(Exception e) {
			warn(shell, "\u4fdd\u5b58\u5382\u65b9\u6cd5\u5931\u8d25\uff1a" + e.getMessage());
		}
	}

	private void restoreDefaultPackage(Shell shell) {

		MessageBox confirm = new MessageBox(shell, SWT.ICON_WARNING | SWT.OK | SWT.CANCEL);
		confirm.setText("\u7ed3\u679c");
		confirm.setMessage("\u52a0\u8f7d\u793a\u4f8b\u65b9\u6cd5\u4f1a\u8986\u76d6\u5f53\u524d\u7ec4\u5206\u8868\uff0c\u5e76\u6e05\u9664\u5df2\u5199\u5165\u7684 RF \u4e0e\u591a\u70b9\u6821\u6b63\u70b9\u3002\u793a\u4f8b\u65b9\u6cd5\u4e0d\u662f\u65b0\u5efa\u65b9\u6cd5\u7684\u8d77\u70b9\u3002\u9700\u91cd\u65b0\u505a\u6df7\u6807\u6821\u6b63\u540e\u518d\u5b9a\u91cf\u3002");
		if(confirm.open() != SWT.OK) {
			return;
		}
		BaijiuMethodIO.restoreBundledDefaultPackage(settings);
		BaijiuPreferences.saveMethod(settings);
		loadFields();
		fillMethodTable();
		fillMatchTables();
		fillMultipointTables();
		updateInjectedLabel();
		fillResultTable(null);
		clearGbPanel();
		setStatus("\u5df2\u52a0\u8f7d\u793a\u4f8b\u65b9\u6cd5\u3002" + BaijiuCalibrationGate.OPERATOR_HINT);
	}

	private void loadPlantMethod(Shell shell) {

		FileDialog dialog = new FileDialog(shell, SWT.OPEN);
		dialog.setFilterExtensions(new String[] {BaijiuMethodIO.FILE_EXTENSION, "*.properties"});
		String path = dialog.open();
		if(path == null || path.isEmpty()) {
			return;
		}
		try {
			BaijiuMethodIO.load(Path.of(path), settings);
			BaijiuPreferences.saveMethod(settings);
			loadFields();
			fillMethodTable();
			fillMatchTables();
			fillMultipointTables();
			updateInjectedLabel();
			fillResultTable(null);
			clearGbPanel();
			setStatus("\u5df2\u52a0\u8f7d\u65b9\u6cd5\uff1a" + path);
		} catch(Exception e) {
			warn(shell, "\u52a0\u8f7d\u5382\u65b9\u6cd5\u5931\u8d25\uff1a" + e.getMessage());
		}
	}

	private void fillResultTable(BaijiuAnalysisResult result) {

		resultTable.removeAll();
		if(result == null) {
			BaijiuPlantLayout.fitColumns(resultTable);
			return;
		}
		for(BaijiuQuantRow row : result.getRows()) {
			TableItem item = new TableItem(resultTable, SWT.NONE);
			item.setText(0, settings.displayName(row.getCompound()));
			item.setText(1, format(row.getExpectedRtMin(), 3));
			item.setText(2, Double.isNaN(row.getMatchedRtMin()) ? "-" : format(row.getMatchedRtMin(), 3));
			item.setText(3, row.getArea() <= 0.0d ? "-" : format(row.getArea(), 1));
			item.setText(4, row.getResponseFactor() == null ? "-" : format(row.getResponseFactor(), 4));
			if(row.getCompound().isInternalStandard()) {
				item.setText(5, BaijiuTerms.ISTD);
				item.setText(6, BaijiuTerms.ISTD);
			} else {
				item.setText(5, row.getConcentrationGL() == null ? "-" : format(row.getConcentrationGL(), 4));
				item.setText(6, "\u5426");
			}
			item.setText(7, row.getOverLimitLabel());
			item.setText(8, row.getRemark());
		}
		BaijiuPlantLayout.fitColumns(resultTable);
	}

	private void fillMethodTable() {

		methodTable.removeAll();
		for(BaijiuCompound compound : settings.components()) {
			TableItem item = new TableItem(methodTable, SWT.NONE);
			item.setData(compound);
			item.setText(0, settings.displayName(compound) + (compound.isInternalStandard() ? "\uff08\u5185\u6807\uff09" : ""));
			item.setText(1, format(compound.getVendorRtMin(), 3));
			item.setText(2, format(settings.expectedRtMin(compound), 3));
			item.setText(3, format(settings.windowMin(compound), 3));
			item.setText(4, BaijiuTerms.yesNo(settings.isQuantified(compound)));
			item.setText(5, BaijiuTerms.yesNo(settings.isGb2757Target(compound)));
			item.setText(6, format(settings.mixGramsPerLiter(compound), 4));
			Double rf = settings.responseFactor(compound.getId());
			item.setText(7, rf == null ? "-" : format(rf, 4));
			item.setText(8, compound.getNote());
		}
		BaijiuPlantLayout.fitColumns(methodTable);
	}

	private void fillMatchTables() {

		if(matchTable == null || matchTable.isDisposed()) {
			return;
		}
		matchTable.removeAll();
		unmatchedTable.removeAll();
		IChromatogram chromatogram = chromatogram();
		lastMatch = PeakMatcher.matchDetailed(chromatogram == null ? List.of() : chromatogram.getPeaks(), settings);
		for(BaijiuCompound compound : settings.components()) {
			TableItem item = new TableItem(matchTable, SWT.NONE);
			item.setData(compound);
			var match = lastMatch.get(compound.getId());
			item.setText(0, settings.displayName(compound));
			item.setText(1, format(settings.expectedRtMin(compound), 3));
			if(match == null) {
				item.setText(2, "-");
				item.setText(3, "-");
				item.setText(4, compound.isInternalStandard() ? "\u662f" : "\u5426");
				item.setText(5, "\u672a\u5339\u914d");
			} else {
				item.setData("peak", match.getPeak());
				item.setText(2, format(match.getRetentionTimeMin(), 3));
				item.setText(3, format(match.getArea(), 1));
				item.setText(4, compound.isInternalStandard() ? "\u662f" : "\u5426");
				item.setText(5, PeakMatcher.hasIntegratedArea(match.getPeak()) ? "\u5df2\u5339\u914d" : "\u5df2\u5339\u914d\uff08\u672a\u79ef\u5206\uff09");
			}
		}
		for(IPeak peak : lastMatch.getUnmatched()) {
			TableItem item = new TableItem(unmatchedTable, SWT.NONE);
			item.setData(peak);
			item.setText(0, format(PeakMatcher.retentionTimeMin(peak), 3));
			item.setText(1, format(PeakMatcher.area(peak), 1));
		}
		BaijiuPlantLayout.fitColumns(matchTable);
		BaijiuPlantLayout.fitColumns(unmatchedTable);
		if(assignCompound != null && !assignCompound.isDisposed()) {
			int selected = assignCompound.getSelectionIndex();
			assignCompound.setItems(compoundLabels());
			if(selected >= 0 && selected < assignCompound.getItemCount()) {
				assignCompound.select(selected);
			} else if(assignCompound.getItemCount() > 0) {
				assignCompound.select(0);
			}
		}
	}

	private void loadSelectedCompound() {

		int index = methodTable.getSelectionIndex();
		if(index < 0) {
			selectedCompound = null;
			return;
		}
		selectedCompound = (BaijiuCompound)methodTable.getItem(index).getData();
		editName.setText(settings.displayName(selectedCompound));
		editRt.setText(format(settings.expectedRtMin(selectedCompound), 3));
		editWindow.setText(format(settings.windowMin(selectedCompound), 3));
		editMix.setText(format(settings.mixGramsPerLiter(selectedCompound), 4));
		Double rf = settings.responseFactor(selectedCompound.getId());
		editRf.setText(rf == null ? "" : format(rf, 4));
		boolean analyte = !selectedCompound.isInternalStandard();
		editMix.setEnabled(analyte);
		editRf.setEnabled(analyte);
		editQuantify.setEnabled(analyte);
		editGb2757.setEnabled(analyte);
		editQuantify.setSelection(settings.isQuantified(selectedCompound));
		editGb2757.setSelection(settings.isGb2757Target(selectedCompound));
	}

	private void applyCompoundEdit() {

		if(selectedCompound == null) {
			return;
		}
		try {
			String name = editName.getText() == null ? "" : editName.getText().trim();
			double rt = parse(editRt.getText());
			double window = parse(editWindow.getText());
			Double rf = null;
			double mix = Double.NaN;
			if(!selectedCompound.isInternalStandard()) {
				mix = parse(editMix.getText());
				if(!editRf.getText().isBlank()) {
					rf = Double.valueOf(parse(editRf.getText()));
					if(!BaijiuCalibrationGate.isValidResponseFactor(rf.doubleValue())) {
						throw new IllegalArgumentException("RF 必须是大于 0 的有限数；留空表示清除手工 RF。");
					}
				}
			}
			if(!name.isEmpty()) {
				settings.getCompoundNames().put(selectedCompound.getId(), name);
			}
			settings.getInstrumentRtMin().put(selectedCompound.getId(), rt);
			settings.getWindowMin().put(selectedCompound.getId(), window);
			if(!selectedCompound.isInternalStandard()) {
				settings.getMixGramsPerLiter().put(selectedCompound.getId(), mix);
				if(rf == null) {
					settings.getResponseFactors().remove(selectedCompound.getId());
				} else if(BaijiuCalibrationGate.isValidResponseFactor(rf.doubleValue())) {
					settings.getResponseFactors().put(selectedCompound.getId(), rf);
				}
				settings.setQuantified(selectedCompound.getId(), editQuantify.getSelection());
				settings.setGb2757Target(selectedCompound.getId(), editGb2757.getSelection());
			}
			fillMethodTable();
			fillMatchTables();
			recalculateQuiet();
		} catch(IllegalArgumentException e) {
			setStatus("\u8f93\u5165\u65e0\u6548\uff0c\u7ec4\u5206\u4fee\u6539\u5df2\u53d6\u6d88\uff1a" + e.getMessage());
		}
	}

	private void loadSelectedMatchedPeak() {

		int index = matchTable.getSelectionIndex();
		if(index < 0) {
			selectedMatchedPeak = null;
			return;
		}
		Object peak = matchTable.getItem(index).getData("peak");
		selectedMatchedPeak = peak instanceof IPeak value ? value : null;
		if(selectedMatchedPeak != null) {
			peakStart.setText(format(PeakMatcher.startRetentionTime(selectedMatchedPeak) / 60000.0d, 3));
			peakStop.setText(format(PeakMatcher.stopRetentionTime(selectedMatchedPeak) / 60000.0d, 3));
		}
	}

	private void loadSelectedUnmatchedPeak() {

		int index = unmatchedTable.getSelectionIndex();
		if(index < 0) {
			selectedUnmatchedPeak = null;
			return;
		}
		selectedUnmatchedPeak = (IPeak)unmatchedTable.getItem(index).getData();
	}

	private void assignUnmatched(Shell shell) {

		if(selectedUnmatchedPeak == null) {
			warn(shell, "\u8bf7\u5148\u5728\u672a\u5339\u914d\u5cf0\u8868\u4e2d\u9009\u62e9\u4e00\u4e2a\u5cf0\u3002");
			return;
		}
		int compoundIndex = assignCompound.getSelectionIndex();
		if(compoundIndex < 0) {
			warn(shell, "\u8bf7\u9009\u62e9\u8981\u6307\u5b9a\u7684\u7ec4\u5206\u3002");
			return;
		}
		BaijiuCompound compound = settings.components().get(compoundIndex);
		settings.assignCompound(compound.getId(), PeakMatcher.retentionTimeMin(selectedUnmatchedPeak));
		selectedUnmatchedPeak = null;
		fillMethodTable();
		fillMatchTables();
		recalculateQuiet();
		setStatus("\u5df2\u5c06\u672a\u5339\u914d\u5cf0\u6307\u5b9a\u7ed9 " + settings.displayName(compound) + "\uff0c\u5e76\u5df2\u91cd\u7b97\u5b9a\u91cf\u3002");
	}

	private void applyPeakBounds(Shell shell) {

		if(selectedMatchedPeak == null) {
			warn(shell, "\u8bf7\u5148\u5728\u5339\u914d\u8868\u4e2d\u9009\u62e9\u4e00\u4e2a\u5df2\u5339\u914d\u7684\u7ec4\u5206\u3002");
			return;
		}
		double start;
		double stop;
		try {
			start = parse(peakStart.getText());
			stop = parse(peakStop.getText());
		} catch(IllegalArgumentException e) {
			setStatus("\u8f93\u5165\u65e0\u6548\uff0c\u5cf0\u8fb9\u754c\u4fee\u6539\u5df2\u53d6\u6d88\uff1a" + e.getMessage());
			return;
		}
		String message = BaijiuPeakBounds.replaceBounds(chromatogram(), selectedMatchedPeak, start, stop);
		if(!message.isEmpty()) {
			warn(shell, message);
			setStatus(message);
			return;
		}
		BaijiuAnalysisEngine.refreshSelection(chromatogramSelection);
		fillMatchTables();
		recalculateQuiet();
		setStatus("\u5df2\u66f4\u65b0\u5cf0\u8fb9\u754c\u5e76\u91cd\u7b97\u5b9a\u91cf\u3002");
	}

	private BaijiuSampleInfo readSample() {

		BaijiuSampleInfo sample = new BaijiuSampleInfo();
		sample.setSampleNo(sampleNo.getText());
		sample.setLiquorName(liquorName.getText());
		sample.setBatchNo(batchNo.getText());
		int aromaIndex = aroma.getSelectionIndex();
		sample.setAromaType(aromaIndex >= 0 ? BaijiuAromaType.values()[aromaIndex] : BaijiuAromaType.NONG);
		sample.setAbvPercent(parse(abv.getText(), 0.0d));
		sample.setAnalyst(analyst.getText());
		sample.setDateText(dateText.getText());
		int rawIndex = rawMaterial.getSelectionIndex();
		sample.setRawMaterial(rawIndex >= 0 ? BaijiuRawMaterial.values()[rawIndex] : BaijiuRawMaterial.GRAIN);
		return sample;
	}

	private boolean collectAll() {

		try {
			double samplingRateHz = parse(samplingHz.getText());
			double runtime = parse(runTimeMin.getText());
			double istdStockGramsPerLiter = parse(istdStock.getText());
			double mixIstdGramsPerLiter = parse(mixIstd.getText());
			double sampleVolumeMl = parse(sampleMl.getText());
			double istdVolumeMl = parse(istdMl.getText());
			double defaultWindowMin = parse(windowMin.getText());
			double grainLimitValue = parse(grainLimit.getText());
			double otherLimitValue = parse(otherLimit.getText());
			parse(abv.getText());
			if(mixScale != null && !mixScale.isDisposed()) {
				parse(mixScale.getText());
			}
			settings.setMethodName(methodName.getText());
			settings.setColumnSummary(columnSummary.getText());
			settings.setOvenProgram(ovenProgram.getText());
			settings.setSamplingRateHz(samplingRateHz);
			settings.setRunTimeMin(runtime);
			settings.setIstdName(istdName.getText());
			int templateIndex = aromaTemplate.getSelectionIndex();
			settings.setAromaTemplate(templateIndex >= 0 ? BaijiuAromaType.values()[templateIndex] : BaijiuAromaType.NONG);
			settings.setIstdStockGramsPerLiter(istdStockGramsPerLiter);
			settings.setMixIstdGramsPerLiter(mixIstdGramsPerLiter);
			settings.setSampleVolumeMl(sampleVolumeMl);
			settings.setIstdVolumeMl(istdVolumeMl);
			settings.setDefaultWindowMin(defaultWindowMin);
			settings.setGb2757GrainLimit100VolGL(grainLimitValue);
			settings.setGb2757OtherLimit100VolGL(otherLimitValue);
		} catch(IllegalArgumentException e) {
			setStatus("\u8f93\u5165\u65e0\u6548\uff0c\u64cd\u4f5c\u5df2\u53d6\u6d88\uff1a" + e.getMessage());
			return false;
		}
		if(reportHeader != null) {
			reportHeader.save();
		}
		updateInjectedLabel();
		return true;
	}

	private void updateInjectedLabel() {

		if(injectedIstd == null || injectedIstd.isDisposed()) {
			return;
		}
		try {
			double stock = parse(istdStock.getText());
			double vs = parse(sampleMl.getText());
			double vi = parse(istdMl.getText());
			double injected = net.openchrom.xxd.processor.supplier.baijiu.core.InternalStandardMath.injectedIstdGramsPerLiter(stock, vs, vi);
			String name = istdName == null || istdName.isDisposed() ? settings.getIstdName() : istdName.getText();
			injectedIstd.setText("\u8fdb\u6837\u5185\u6807\u6d53\u5ea6 = " + format(injected, 4) + " g/L    \u5185\u6807\uff1a" + name + "    \u9ed8\u8ba4\u52a0\u6807 1.00 mL + 0.10 mL");
		} catch(IllegalArgumentException e) {
			injectedIstd.setText("\u8fdb\u6837\u5185\u6807\u6d53\u5ea6 = --    \u8bf7\u8f93\u5165\u6709\u6548\u6570\u503c");
		}
	}

	private void syncHostChromatogram() {

		chromatogramSelection = ChromatogramBridge.resolve(partService);
	}

	private void installChromatogramWatch(Composite parent) {

		if(parent == null || parent.isDisposed() || partService == null) {
			return;
		}
		try {
			MPart active = partService.getActivePart();
			IEclipseContext context = active == null ? null : active.getContext();
			IEventBroker broker = context == null ? null : context.get(IEventBroker.class);
			if(broker == null) {
				return;
			}
			EventHandler handler = this::onChromatogramStackSelected;
			broker.subscribe(UIEvents.ElementContainer.TOPIC_SELECTEDELEMENT, handler);
			parent.addDisposeListener(e -> {
				try {
					broker.unsubscribe(handler);
				} catch(RuntimeException | LinkageError ex) {
					// part already gone
				}
			});
		} catch(RuntimeException | LinkageError e) {
			// community dialog has no plant event broker
		}
	}

	private void onChromatogramStackSelected(Event event) {

		if(event == null) {
			return;
		}
		Object container = event.getProperty(UIEvents.EventTags.ELEMENT);
		if(!(container instanceof MUIElement element) || !BaijiuPerspectiveIds.CHROMATOGRAM_STACK_ID.equals(element.getElementId())) {
			return;
		}
		Composite host = headerChromatogram == null ? null : headerChromatogram.getParent();
		if(host == null || host.isDisposed()) {
			return;
		}
		host.getDisplay().asyncExec(() -> {
			if(headerChromatogram == null || headerChromatogram.isDisposed()) {
				return;
			}
			syncHostChromatogram();
			refreshChromatogramLabel();
		});
	}

	private void refreshChromatogramLabel() {

		String text = currentChromatogramText();
		if(chromatogramLabel != null && !chromatogramLabel.isDisposed()) {
			chromatogramLabel.setText(text);
		}
		if(headerChromatogram != null && !headerChromatogram.isDisposed()) {
			headerChromatogram.setText(text);
		}
	}

	private String currentChromatogramText() {

		String file = ChromatogramBridge.activeFileLabel(partService);
		IChromatogram chromatogram = chromatogram();
		if((file == null || file.isEmpty()) && chromatogram == null) {
			return "\u5f53\u524d\u8c31\u56fe\uff1a\u672a\u6253\u5f00";
		}
		if(file == null || file.isEmpty()) {
			file = chromatogram.getName();
			if(file == null || file.isEmpty()) {
				file = chromatogram.getSampleName();
			}
			if(file == null) {
				file = "";
			}
		}
		String peaks = chromatogram == null ? "" : "    \u5cf0\u6570\uff1a" + chromatogram.getPeaks().size();
		return "\u5f53\u524d\u8c31\u56fe\uff1a" + file + peaks;
	}

	private IChromatogram chromatogram() {

		return chromatogramSelection == null ? null : chromatogramSelection.getChromatogram();
	}

	private void setStatus(String text) {

		if(status != null && !status.isDisposed()) {
			status.setText(text == null ? "" : text);
		}
	}

	private static Button labeledCheck(Composite parent, String title) {

		Button button = new Button(parent, SWT.CHECK);
		button.setText(title);
		button.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false));
		return button;
	}

	private static BaijiuPlantButton button(Composite parent, String title, org.eclipse.swt.widgets.Listener listener) {

		if(primaryAction(title)) {
			return BaijiuPlantLayout.railPrimary(parent, title, listener);
		}
		return BaijiuPlantLayout.railCommand(parent, title, listener);
	}

	private static boolean primaryAction(String title) {

		return "\u4fdd\u5b58\u65b9\u6cd5".equals(title) //
				|| "\u63a8\u8350\u79ef\u5206".equals(title) //
				|| "\u751f\u6210\u62a5\u544a".equals(title) //
				|| "\u5b9a\u91cf\u5e76\u5199\u56de\u5cf0\u8868".equals(title);
	}

	private static String[] labels(BaijiuAromaType[] types) {

		String[] labels = new String[types.length];
		for(int i = 0; i < types.length; i++) {
			labels[i] = types[i].getLabel();
		}
		return labels;
	}

	private String[] compoundLabels() {

		List<BaijiuCompound> compounds = settings.components();
		String[] labels = new String[compounds.size()];
		for(int i = 0; i < compounds.size(); i++) {
			BaijiuCompound compound = compounds.get(i);
			labels[i] = settings.displayName(compound) + (compound.isInternalStandard() ? "\uff08\u5185\u6807\uff09" : "");
		}
		return labels;
	}

	private static String format(double value, int decimals) {

		if(Double.isNaN(value)) {
			return "";
		}
		return String.format(Locale.US, "%." + decimals + "f", value);
	}

	private static double parse(String text) {

		if(text == null || text.isBlank()) {
			throw new IllegalArgumentException("\u6570\u503c\u4e0d\u80fd\u4e3a\u7a7a\u3002");
		}
		try {
			double value = Double.parseDouble(text.trim().replace(',', '.'));
			if(!Double.isFinite(value)) {
				throw new IllegalArgumentException("\u6570\u503c\u5fc5\u987b\u662f\u6709\u9650\u6570\u3002");
			}
			return value;
		} catch(NumberFormatException e) {
			throw new IllegalArgumentException("\u6570\u503c\u683c\u5f0f\u65e0\u6548\uff1a" + text, e);
		}
	}

	private static double parse(String text, double fallback) {

		return text == null || text.isBlank() ? fallback : parse(text);
	}

	private static void warn(Shell shell, String message) {

		MessageBox box = new MessageBox(shell, SWT.ICON_WARNING);
		box.setText("\u7ed3\u679c");
		box.setMessage(message);
		box.open();
	}
}
