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
import net.openchrom.xxd.processor.supplier.baijiu.core.ExternalStandardMath;
import net.openchrom.xxd.processor.supplier.baijiu.core.InternalStandardMath;
import net.openchrom.xxd.processor.supplier.baijiu.core.MatchedPeak;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuAnalysisResult;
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
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuRecommendedIntegration;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuReportExport;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuReportHeader;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuReportSupport;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuSampleInfo;
import net.openchrom.xxd.processor.supplier.baijiu.core.BaijiuTerms;
import net.openchrom.xxd.processor.supplier.baijiu.core.PeakMatchResult;
import net.openchrom.xxd.processor.supplier.baijiu.core.QuantResultArchive;
import net.openchrom.xxd.processor.supplier.baijiu.core.QuantitationMethod;
import net.openchrom.xxd.processor.supplier.baijiu.core.WorkingCurve;
import net.openchrom.xxd.processor.supplier.baijiu.core.PeakMatcher;
import net.openchrom.xxd.processor.supplier.baijiu.ui.BaijiuPerspectiveIds;
import net.openchrom.xxd.processor.supplier.baijiu.ui.ChromatogramBridge;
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
	private Text carrierGas;
	private Text splitRatio;
	private Text injectorTemp;
	private Text detectorTemp;
	private Text sampleNo;
	private Text liquorName;
	private Text batchNo;
	/**
	 * Alcohol content stays on the sample record when an older file has it.
	 * The default form no longer asks for it.
	 */
	private double retainedAbv;
	private Text analyst;
	private Text dateText;
	private Composite istdGroup;
	private Text istdStock;
	private Text mixIstd;
	private Text sampleMl;
	private Text istdMl;
	private Text windowMin;
	private Label injectedIstd;
	private Label chromatogramLabel;
	private Label headerChromatogram;
	private Label status;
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
	private Page singlePage;
	private Table calibrationTable;
	private Text knownConcentration;
	private Combo quantMethodCombo;
	private Combo curveOrderCombo;
	private Button quantifyByHeightBox;
	private Button curveThroughOrigin;
	private Button editIstd;
	private Text multiplierText;
	private Text divisorText;
	private Table archiveTable;
	private Label curveEquation;
	private WorkingCurveCanvas curveCanvas;
	private BaijiuAnalysisResult lastResult;

	/**
	 * One plant page. The modal shell still uses every tab; the left nav
	 * does not.
	 */
	public enum Page {

		METHOD, CALIBRATE, RESULT
	}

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

	/**
	 * Plant nav page. No inner 样品 / 组分方法 / 校正 / 定量 / 报告 tabs.
	 */
	public static void createIn(Composite parent, IChromatogramSelection chromatogramSelection, EPartService partService, String page) {

		BaijiuAnalysisShell ui = new BaijiuAnalysisShell(chromatogramSelection, partService);
		ui.createSinglePage(parent, Page.valueOf(page));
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

	private void createSinglePage(Composite parent, Page page) {

		this.singlePage = page;
		this.dialogChrome = false;
		Composite root = BaijiuPlantLayout.pageBody(parent);
		createWorkflowHeader(root);
		/*
		 * The shared tab folder used to grab the leftover height. A single
		 * page's rail reports a 1×1 preferred size, so without this the
		 * tables and actions collapse and only the chromatogram line shows.
		 */
		Composite chrome = switch(page) {
			case METHOD -> createMethodPage(root);
			case CALIBRATE -> createStandardCalibrationPage(root);
			case RESULT -> createSampleTab(root);
			default -> createSampleTab(root);
		};
		if(chrome != null && !chrome.isDisposed()) {
			chrome.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		}
		status = BaijiuPlantLayout.hint(root, "");
		loadFields();
		refreshChromatogramLabel();
		installChromatogramWatch(parent);
		fillMethodTable();
		fillMatchTables();
		fillCalibrationTable();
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
		if(singlePage != Page.RESULT) {
			BaijiuPlantLayout.hint(root, BaijiuTerms.GLOSSARY + " \u719f\u7ec3\u64cd\u4f5c\u5458\u53ef\u76f4\u63a5\u7528\u672c\u7a97\uff1b\u65b0\u64cd\u4f5c\u5458\u53ef\u8d70\u300c\u4e09\u6b65\u5411\u5bfc\u300d\u3002");
		}

		Composite sampleGroup = BaijiuPlantLayout.group(root, "\u6837\u54c1\u4fe1\u606f", 1);
		Composite idRow = BaijiuPlantLayout.row(sampleGroup, 4);
		sampleNo = BaijiuPlantLayout.labeledText(idRow, BaijiuReportSupport.SAMPLE_NO, BaijiuPlantLayout.SAMPLE_ID);
		liquorName = BaijiuPlantLayout.labeledText(idRow, BaijiuReportSupport.LIQUOR_NAME, BaijiuPlantLayout.SAMPLE_NAME);
		Composite metaRow = BaijiuPlantLayout.row(sampleGroup, 6);
		batchNo = BaijiuPlantLayout.labeledText(metaRow, BaijiuReportSupport.BATCH_NO, BaijiuPlantLayout.SAMPLE_ID);
		analyst = BaijiuPlantLayout.labeledText(metaRow, BaijiuReportSupport.ANALYST, BaijiuPlantLayout.PERSON);
		dateText = BaijiuPlantLayout.labeledText(metaRow, BaijiuReportSupport.ANALYSIS_DATE, BaijiuPlantLayout.DATE);

		button(rail, "\u8bfb\u53d6\u5f53\u524d\u8c31\u56fe", e -> reloadChromatogram());
		button(rail, "\u63a8\u8350\u79ef\u5206", e -> recommendedIntegrate(parent.getShell()));
		if(singlePage == Page.RESULT && settings.internalStandard() != null) {
			Composite istdRow = BaijiuPlantLayout.row(sampleGroup, 6);
			istdStock = BaijiuPlantLayout.labeledText(istdRow, "\u672c\u9488\u5185\u6807\u8d2e\u5907\u6db2 g/L", BaijiuPlantLayout.NUMERIC);
			sampleMl = BaijiuPlantLayout.labeledText(istdRow, "\u6837\u54c1\u4f53\u79ef mL", BaijiuPlantLayout.ABV);
			istdMl = BaijiuPlantLayout.labeledText(istdRow, "\u5185\u6807\u4f53\u79ef mL", BaijiuPlantLayout.ABV);
		}
		if(singlePage == Page.RESULT) {
			button(rail, "\u5b58\u6863", e -> archiveCurrentResult());
			button(rail, "\u53d6\u5e73\u5747\u6863", e -> averageArchiveIntoTable());
			button(rail, "\u6e05\u6863", e -> clearSelectedArchive());
			button(rail, "\u8054\u5408\u8ba1\u7b97", e -> openJointCalculation(parent.getShell()));
		}
		if(singlePage != Page.RESULT) {
			button(rail, "\u7528\u5f53\u524d\u8c31\u56fe\u505a\u6821\u6b63", e -> calibrate(parent.getShell()));
			button(rail, "\u9884\u89c8/\u6253\u5370\u62a5\u544a", e -> report(parent.getShell()));
			button(rail, "\u5bfc\u51fa\u7ed3\u679c CSV", e -> exportCsv(parent.getShell()));
			button(rail, "\u8bb8\u53ef / \u7248\u672c\u2026", e -> {
				BaijiuLicenseShell.open(parent.getShell());
				setStatus(BaijiuLicenseGate.statusLine());
			});
		}
		button(rail, "\u5b9a\u91cf\u5e76\u5199\u56de\u5cf0\u8868", e -> quantify(parent.getShell(), true, true));
		addPageAction(rail);
		if(singlePage != Page.RESULT) {
			BaijiuPlantLayout.hint(root, BaijiuLicenseGate.OPERATOR_HINT + " " + BaijiuCalibrationGate.OPERATOR_HINT + " \u65e0\u5185\u6807\u65f6\u300c\u7528\u5f53\u524d\u8c31\u56fe\u505a\u6821\u6b63\u300d\u5199\u5355\u70b9\u5916\u6807 RF\uff1b\u6709\u5185\u6807\u65f6\u4ecd\u5199\u5355\u70b9\u5185\u6807\u3002");
		}

		resultTable = singlePage == Page.RESULT ? BaijiuPlantLayout.fillingTable(root, 180) : BaijiuPlantLayout.table(root, 148);
		String[] columns = singlePage == Page.RESULT ? new String[]{"\u7ec4\u5206", "RT", "\u5cf0\u9762\u79ef", "RF", "\u542b\u91cf"} : new String[]{"\u7ec4\u5206", "\u671f\u671bRT", "\u5339\u914dRT", "\u5cf0\u9762\u79ef", "\u54cd\u5e94\u56e0\u5b50", "\u542b\u91cf g/L", "\u5907\u6ce8"};
		int[] widths = singlePage == Page.RESULT ? new int[]{120, 80, 100, 80, 90} : new int[]{100, 70, 70, 80, 70, 80, 160};
		for(int i = 0; i < columns.length; i++) {
			BaijiuPlantLayout.column(resultTable, columns[i], widths[i]);
		}
		if(singlePage != Page.RESULT) {
			BaijiuPlantLayout.fillTrailingColumn(resultTable);
		}
		return page.chrome();
	}

	private Composite createMethodPage(Composite parent) {

		BaijiuPlantLayout.WorkbenchPage page = BaijiuPlantLayout.railTab(parent);
		Composite root = page.main();
		Composite rail = page.rail();
		BaijiuPlantLayout.hint(root, "\u7ec4\u5206\u8868\u4fdd\u5b58\u540d\u79f0\u3001\u4fdd\u7559\u65f6\u95f4\u3001\u7a97\u53e3\u548c\u662f\u5426\u5185\u6807\u3002\u9ed8\u8ba4\u5355\u70b9\u5916\u6807\uff1b\u6307\u5b9a\u5185\u6807\u540e\u6309\u5185\u6807\u6cd5\u3002");
		methodName = BaijiuPlantLayout.labeledText(root, "\u65b9\u6cd5\u540d\u79f0", BaijiuPlantLayout.METHOD);
		quantMethodCombo = BaijiuPlantLayout.labeledCombo(root, "\u5b9a\u91cf\u65b9\u6cd5", new String[]{QuantitationMethod.NORMALIZATION.label(), QuantitationMethod.CORRECTED_NORMALIZATION.label(), QuantitationMethod.SINGLE_POINT.label(), QuantitationMethod.MULTI_POINT.label()}, BaijiuPlantLayout.METHOD);
		Composite scaleRow = BaijiuPlantLayout.row(root, 6);
		quantifyByHeightBox = labeledCheck(scaleRow, "\u6309\u5cf0\u9ad8");
		multiplierText = BaijiuPlantLayout.labeledText(scaleRow, "\u4e58\u6570", BaijiuPlantLayout.NUMERIC);
		divisorText = BaijiuPlantLayout.labeledText(scaleRow, "\u9664\u6570", BaijiuPlantLayout.NUMERIC);
		curveOrderCombo = BaijiuPlantLayout.labeledCombo(scaleRow, "\u66f2\u7ebf\u9636\u6b21", new String[]{"1 \u76f4\u7ebf", "2 \u629b\u7269\u7ebf"}, BaijiuPlantLayout.NUMERIC);
		curveThroughOrigin = labeledCheck(scaleRow, "\u8fc7\u96f6");
		button(rail, "\u6dfb\u52a0\u7ec4\u5206", e -> addComponentRow());
		button(rail, "\u5220\u9664\u7ec4\u5206", e -> removeComponentRow(parent.getShell()));
		button(rail, "\u65b0\u5efa\u65b9\u6cd5", e -> newBlankMethod());
		button(rail, "\u4fdd\u5b58\u65b9\u6cd5", e -> saveMethod(parent.getShell()));
		button(rail, "\u52a0\u8f7d\u65b9\u6cd5", e -> loadPlantMethod(parent.getShell()));
		button(rail, "\u53e6\u5b58\u65b9\u6cd5", e -> savePlantMethod(parent.getShell()));
		methodTable = BaijiuPlantLayout.table(root, 200);
		String[] columns = {"\u7ec4\u5206", "\u672c\u673aRT", "\u7a97\u53e3", "\u5185\u6807"};
		int[] widths = {140, 90, 80, 64};
		for(int i = 0; i < columns.length; i++) {
			BaijiuPlantLayout.column(methodTable, columns[i], widths[i]);
		}
		BaijiuPlantLayout.fillTrailingColumn(methodTable);
		methodTable.addListener(SWT.Selection, e -> loadSelectedCompound());
		Composite editor = BaijiuPlantLayout.row(root, 6);
		editName = BaijiuPlantLayout.labeledText(editor, "\u7ec4\u5206\u540d", BaijiuPlantLayout.COMPOUND_NAME);
		editRt = BaijiuPlantLayout.labeledText(editor, "\u672c\u673aRT", BaijiuPlantLayout.NUMERIC);
		editWindow = BaijiuPlantLayout.labeledText(editor, "\u7a97\u53e3", BaijiuPlantLayout.NUMERIC);
		editIstd = labeledCheck(editor, "\u5185\u6807");
		button(rail, "\u5e94\u7528\u9009\u4e2d\u884c", e -> applyCompoundEdit());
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

		istdGroup = BaijiuPlantLayout.group(root, "\u5185\u6807", 1);
		istdName = BaijiuPlantLayout.labeledText(istdGroup, "\u5185\u6807\u540d\u79f0", BaijiuPlantLayout.ISTD_NAME);
		Composite istdRow = BaijiuPlantLayout.row(istdGroup, 6);
		istdStock = BaijiuPlantLayout.labeledText(istdRow, "\u5185\u6807\u8d2e\u5907\u6db2 g/L", BaijiuPlantLayout.NUMERIC);
		sampleMl = BaijiuPlantLayout.labeledText(istdRow, "\u6837\u54c1\u4f53\u79ef mL", BaijiuPlantLayout.ABV);
		istdMl = BaijiuPlantLayout.labeledText(istdRow, "\u5185\u6807\u4f53\u79ef mL", BaijiuPlantLayout.ABV);
		mixIstd = BaijiuPlantLayout.labeledText(istdGroup, "\u6df7\u6807\u5185\u6807\u6d53\u5ea6 g/L", BaijiuPlantLayout.NUMERIC);
		injectedIstd = BaijiuPlantLayout.hint(istdGroup, "");
		istdStock.addModifyListener(e -> updateInjectedLabel());
		sampleMl.addModifyListener(e -> updateInjectedLabel());
		istdMl.addModifyListener(e -> updateInjectedLabel());

		button(rail, "\u6dfb\u52a0\u7ec4\u5206", e -> addComponentRow());
		button(rail, "\u5220\u9664\u7ec4\u5206", e -> removeComponentRow(parent.getShell()));
		button(rail, "\u65b0\u5efa\u65b9\u6cd5", e -> newBlankMethod());
		button(rail, "\u4fdd\u5b58\u65b9\u6cd5", e -> saveMethod(parent.getShell()));
		button(rail, "\u52a0\u8f7d\u65b9\u6cd5", e -> loadPlantMethod(parent.getShell()));
		button(rail, "\u53e6\u5b58\u65b9\u6cd5", e -> savePlantMethod(parent.getShell()));
		button(rail, "\u52a0\u8f7d\u793a\u4f8b\u65b9\u6cd5", e -> restoreDefaultPackage(parent.getShell()));

		methodTable = BaijiuPlantLayout.table(root, 220);
		String[] columns = {"\u7ec4\u5206", "\u5382\u5546RT", "\u672c\u673aRT", "\u7a97\u53e3", BaijiuTerms.QUANTIFY, "\u6df7\u6807 g/L", "RF", "\u8bf4\u660e"};
		int[] widths = {100, 72, 72, 64, 64, 80, 64, 160};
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
		BaijiuPlantLayout.railGap(rail);
		button(rail, "\u5e94\u7528\u9009\u4e2d\u884c", e -> applyCompoundEdit());
		addPageAction(rail);
		BaijiuPlantLayout.hint(root, "\u52fe\u9009\u300c" + BaijiuTerms.QUANTIFY + "\u300d\u624d\u5199\u542b\u91cf\uff1b\u5185\u6807\u56fa\u5b9a\u4e0d\u5b9a\u91cf\u3002\u70b9\u300c\u5e94\u7528\u9009\u4e2d\u884c\u300d\u540e\u53ef\u300c\u4fdd\u5b58\u65b9\u6cd5\u300d\u6216\u300c\u53e6\u5b58\u65b9\u6cd5\u300d\u3002\u5185\u6807\u6d53\u5ea6\u53ea\u5728\u65b9\u6cd5\u6307\u5b9a\u4e86\u5185\u6807\u65f6\u663e\u793a\u3002");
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

	private Composite createStandardCalibrationPage(Composite parent) {

		BaijiuPlantLayout.WorkbenchPage page = BaijiuPlantLayout.railTab(parent);
		Composite root = page.main();
		Composite rail = page.rail();
		BaijiuPlantLayout.hint(root, "\u5f53\u524d\u8c31\u56fe\u4f5c\u4e3a\u6807\u51c6\u3002\u586b\u5199\u5df2\u77e5\u6d53\u5ea6\uff0c\u8ba1\u7b97\u6821\u6b63\u56e0\u5b50\u5e76\u5199\u56de\u65b9\u6cd5\u3002");
		button(rail, "\u8bfb\u53d6\u5f53\u524d\u8c31\u56fe", e -> {
			reloadChromatogram();
			fillCalibrationTable();
		});
		button(rail, "\u63a8\u8350\u79ef\u5206", e -> {
			recommendedIntegrate(parent.getShell());
			fillCalibrationTable();
		});
		button(rail, "\u8ba1\u7b97\u6821\u6b63\u56e0\u5b50", e -> calibrate(parent.getShell()));
		button(rail, "\u4fdd\u5b58\u65b9\u6cd5", e -> saveMethod(parent.getShell()));
		button(rail, "\u5b58\u6863", e -> archiveStandardPoint());
		button(rail, "\u6e05\u6863", e -> clearSelectedArchive());
		button(rail, "\u7528\u6863\u8ba1\u7b97\u5de5\u4f5c\u66f2\u7ebf", e -> fitCurvesFromArchive(parent.getShell()));
		button(rail, "\u8054\u5408\u8ba1\u7b97", e -> openJointCalculation(parent.getShell()));
		Composite knownRow = BaijiuPlantLayout.row(root, 4);
		if(settings.internalStandard() != null) {
			mixIstd = BaijiuPlantLayout.labeledText(knownRow, "\u6807\u51c6\u5185\u6807\u6d53\u5ea6 g/L", BaijiuPlantLayout.NUMERIC);
		}
		knownConcentration = BaijiuPlantLayout.labeledText(knownRow, "\u9009\u4e2d\u7ec4\u5206\u5df2\u77e5\u6d53\u5ea6 g/L", BaijiuPlantLayout.NUMERIC);
		button(rail, "\u5199\u5165\u9009\u4e2d\u6d53\u5ea6", e -> writeKnownConcentration(parent.getShell()));
		calibrationTable = BaijiuPlantLayout.fillingTable(root, 160);
		String[] columns = {"\u7ec4\u5206", "\u672c\u673aRT", "\u5cf0\u9762\u79ef", "\u5df2\u77e5\u6d53\u5ea6 g/L", "RF"};
		int[] widths = {120, 80, 100, 120, 80};
		for(int i = 0; i < columns.length; i++) {
			BaijiuPlantLayout.column(calibrationTable, columns[i], widths[i]);
		}
		calibrationTable.addListener(SWT.Selection, e -> loadKnownConcentration());
		archiveTable = BaijiuPlantLayout.fillingTable(root, 120);
		String[] archiveColumns = {"\u6863", "\u6765\u6e90", "\u7ec4\u5206", "\u6d53\u5ea6", "\u54cd\u5e94", "RF"};
		int[] archiveWidths = {40, 120, 100, 80, 80, 70};
		for(int i = 0; i < archiveColumns.length; i++) {
			BaijiuPlantLayout.column(archiveTable, archiveColumns[i], archiveWidths[i]);
		}
		curveEquation = BaijiuPlantLayout.hint(root, "");
		curveCanvas = new WorkingCurveCanvas(root);
		return page.chrome();
	}

	private Composite createMultipointTab(Composite parent) {

		BaijiuPlantLayout.WorkbenchPage page = BaijiuPlantLayout.railTab(parent);
		Composite root = page.main();
		Composite rail = page.rail();
		BaijiuPlantLayout.hint(root, "\u591a\u70b9\u6821\u6b63\u4ecd\u53ea\u8986\u76d6\u65e2\u6709\u8bd5\u70b9\u7ec4\u5206\u3002\u6bcf\u9488\u58f0\u660e\u6df7\u6807\u500d\u6570\uff0c\u4ece\u5f53\u524d\u8c31\u56fe\u52a0\u70b9\uff1b\u2265 3 \u70b9\u540e\u300c\u62df\u5408\u300d\u3002\u5176\u4f59\u7ec4\u5206\u7528\u300c\u7528\u5f53\u524d\u8c31\u56fe\u505a\u6821\u6b63\u300d\u5199\u5355\u70b9\u54cd\u5e94\u56e0\u5b50\u3002");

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
		setField(methodName, settings.getMethodName());
		setField(columnSummary, settings.getColumnSummary());
		setField(ovenProgram, settings.getOvenProgram());
		setField(samplingHz, format(settings.getSamplingRateHz(), 1));
		setField(runTimeMin, format(settings.getRunTimeMin(), 1));
		setField(istdName, settings.getIstdName());
		setField(carrierGas, settings.getCarrierGas());
		setField(splitRatio, settings.getSplitRatio());
		setField(injectorTemp, settings.getInjectorTempC());
		setField(detectorTemp, settings.getDetectorTempC());
		setField(sampleNo, sample.getSampleNo());
		setField(liquorName, sample.getLiquorName());
		setField(batchNo, sample.getBatchNo());
		retainedAbv = sample.getAbvPercent();
		setField(analyst, sample.getAnalyst());
		setField(dateText, sample.getDateText());
		setField(istdStock, format(settings.getIstdStockGramsPerLiter(), 2));
		setField(mixIstd, format(settings.getMixIstdGramsPerLiter(), 4));
		setField(sampleMl, format(settings.getSampleVolumeMl(), 3));
		setField(istdMl, format(settings.getIstdVolumeMl(), 3));
		setField(windowMin, format(settings.getDefaultWindowMin(), 3));
		setField(multiplierText, format(settings.getConcentrationMultiplier(), 4));
		setField(divisorText, format(settings.getConcentrationDivisor(), 4));
		setField(mixIstd, format(settings.getMixIstdGramsPerLiter(), 4));
		if(quantMethodCombo != null && !quantMethodCombo.isDisposed()) {
			String label = settings.getQuantitationMethod().label();
			for(int i = 0; i < quantMethodCombo.getItemCount(); i++) {
				if(label.equals(quantMethodCombo.getItem(i))) {
					quantMethodCombo.select(i);
				}
			}
		}
		if(curveOrderCombo != null && !curveOrderCombo.isDisposed()) {
			curveOrderCombo.select(settings.getCurveOrder() >= 2 ? 1 : 0);
		}
		if(quantifyByHeightBox != null && !quantifyByHeightBox.isDisposed()) {
			quantifyByHeightBox.setSelection(settings.isQuantifyByHeight());
		}
		if(curveThroughOrigin != null && !curveThroughOrigin.isDisposed()) {
			curveThroughOrigin.setSelection(settings.isCurveThroughOrigin());
		}
		updateIstdChrome();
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
			retainedAbv = fromChrom.getAbvPercent();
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
		fillCalibrationTable();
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
		lastResult = result;
		fillResultTable(result);
		fillMatchTables();
		if(!result.isSuccess()) {
			updateIstdChrome();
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
		updateIstdChrome();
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
		updateIstdChrome();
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
		updateIstdChrome();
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

	private void updateIstdChrome() {

		boolean show = settings.internalStandard() != null;
		if(istdGroup != null && !istdGroup.isDisposed()) {
			istdGroup.setVisible(show);
			Object layoutData = istdGroup.getLayoutData();
			if(layoutData instanceof GridData gridData) {
				gridData.exclude = !show;
			}
			istdGroup.getParent().layout(true, true);
		}
		if(matchTable != null && !matchTable.isDisposed() && matchTable.getColumnCount() > 4) {
			matchTable.getColumn(4).setText(show ? "\u5185\u6807" : "");
			matchTable.getColumn(4).setWidth(show ? 56 : 0);
		}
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
		updateIstdChrome();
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
		confirm.setMessage("\u52a0\u8f7d\u793a\u4f8b\u65b9\u6cd5\u4f1a\u8986\u76d6\u5f53\u524d\u7ec4\u5206\u8868\u3002\u793a\u4f8b\u65b9\u6cd5\u53ea\u6709\u4e09\u4e2a\u7ec4\u5206\uff0c\u6ca1\u6709\u5185\u6807\uff0c\u4e0d\u662f\u65b0\u5efa\u65b9\u6cd5\u7684\u8d77\u70b9\u3002");
		if(confirm.open() != SWT.OK) {
			return;
		}
		BaijiuMethodIO.restoreExampleMethod(settings);
		BaijiuPreferences.saveMethod(settings);
		loadFields();
		fillMethodTable();
		fillMatchTables();
		fillMultipointTables();
		updateInjectedLabel();
		fillResultTable(null);
		updateIstdChrome();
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
			updateIstdChrome();
			setStatus("\u5df2\u52a0\u8f7d\u65b9\u6cd5\uff1a" + path);
		} catch(Exception e) {
			warn(shell, "\u52a0\u8f7d\u5382\u65b9\u6cd5\u5931\u8d25\uff1a" + e.getMessage());
		}
	}

	private void fillResultTable(BaijiuAnalysisResult result) {

		if(resultTable == null || resultTable.isDisposed()) {
			return;
		}
		resultTable.removeAll();
		if(result == null) {
			BaijiuPlantLayout.fitColumns(resultTable);
			return;
		}
		boolean compact = resultTable.getColumnCount() <= 5;
		for(BaijiuQuantRow row : result.getRows()) {
			TableItem item = new TableItem(resultTable, SWT.NONE);
			if(compact) {
				item.setText(0, settings.displayName(row.getCompound()));
				item.setText(1, Double.isNaN(row.getMatchedRtMin()) ? "-" : format(row.getMatchedRtMin(), 3));
				item.setText(2, row.getArea() <= 0.0d ? "-" : format(row.getArea(), 1));
				item.setText(3, row.getResponseFactor() == null ? "-" : format(row.getResponseFactor(), 4));
				item.setText(4, row.getConcentrationGL() == null ? "-" : format(row.getConcentrationGL(), 4));
				continue;
			}
			item.setText(0, settings.displayName(row.getCompound()));
			item.setText(1, format(row.getExpectedRtMin(), 3));
			item.setText(2, Double.isNaN(row.getMatchedRtMin()) ? "-" : format(row.getMatchedRtMin(), 3));
			item.setText(3, row.getArea() <= 0.0d ? "-" : format(row.getArea(), 1));
			item.setText(4, row.getResponseFactor() == null ? "-" : format(row.getResponseFactor(), 4));
			if(row.getCompound().isInternalStandard()) {
				item.setText(5, BaijiuTerms.ISTD);
			} else {
				item.setText(5, row.getConcentrationGL() == null ? "-" : format(row.getConcentrationGL(), 4));
			}
			item.setText(6, row.getRemark());
		}
		BaijiuPlantLayout.fitColumns(resultTable);
	}

	private void fillMethodTable() {

		if(methodTable == null || methodTable.isDisposed()) {
			return;
		}
		methodTable.removeAll();
		if(methodTable.getColumnCount() <= 4) {
			for(BaijiuCompound compound : settings.components()) {
				TableItem item = new TableItem(methodTable, SWT.NONE);
				item.setData(compound);
				item.setText(0, settings.displayName(compound));
				item.setText(1, format(settings.expectedRtMin(compound), 3));
				item.setText(2, format(settings.windowMin(compound), 3));
				item.setText(3, compound.isInternalStandard() ? "\u662f" : "\u5426");
			}
			BaijiuPlantLayout.fitColumns(methodTable);
			return;
		}
		for(BaijiuCompound compound : settings.components()) {
			TableItem item = new TableItem(methodTable, SWT.NONE);
			item.setData(compound);
			item.setText(0, settings.displayName(compound) + (compound.isInternalStandard() ? "\uff08\u5185\u6807\uff09" : ""));
			item.setText(1, format(compound.getVendorRtMin(), 3));
			item.setText(2, format(settings.expectedRtMin(compound), 3));
			item.setText(3, format(settings.windowMin(compound), 3));
			item.setText(4, BaijiuTerms.yesNo(settings.isQuantified(compound)));
			item.setText(5, format(settings.mixGramsPerLiter(compound), 4));
			Double rf = settings.responseFactor(compound.getId());
			item.setText(6, rf == null ? "-" : format(rf, 4));
			item.setText(7, compound.getNote());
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
		updateIstdChrome();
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

		if(methodTable == null || editName == null) {
			return;
		}
		int index = methodTable.getSelectionIndex();
		if(index < 0) {
			selectedCompound = null;
			return;
		}
		selectedCompound = (BaijiuCompound)methodTable.getItem(index).getData();
		editName.setText(settings.displayName(selectedCompound));
		editRt.setText(format(settings.expectedRtMin(selectedCompound), 3));
		editWindow.setText(format(settings.windowMin(selectedCompound), 3));
		if(editIstd != null && !editIstd.isDisposed()) {
			editIstd.setSelection(selectedCompound.isInternalStandard());
			editIstd.setEnabled(BaijiuCatalog.byId(selectedCompound.getId()) == null);
		}
		if(editMix == null || editMix.isDisposed()) {
			return;
		}
		editMix.setText(format(settings.mixGramsPerLiter(selectedCompound), 4));
		Double rf = settings.responseFactor(selectedCompound.getId());
		editRf.setText(rf == null ? "" : format(rf, 4));
		boolean analyte = !selectedCompound.isInternalStandard();
		editMix.setEnabled(analyte);
		editRf.setEnabled(analyte);
		editQuantify.setEnabled(analyte);
		editQuantify.setSelection(settings.isQuantified(selectedCompound));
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
			if(editMix != null && !editMix.isDisposed() && !selectedCompound.isInternalStandard()) {
				mix = parse(editMix.getText());
				if(!editRf.getText().isBlank()) {
					rf = Double.valueOf(parse(editRf.getText()));
					if(!BaijiuCalibrationGate.isValidResponseFactor(settings, rf)) {
						throw new IllegalArgumentException("RF 必须是大于 0 的有限数；留空表示清除手工 RF。");
					}
				}
			}
			if(!name.isEmpty()) {
				settings.getCompoundNames().put(selectedCompound.getId(), name);
			}
			settings.getInstrumentRtMin().put(selectedCompound.getId(), rt);
			settings.getWindowMin().put(selectedCompound.getId(), window);
			if(editIstd != null && !editIstd.isDisposed() && BaijiuCatalog.byId(selectedCompound.getId()) == null) {
				settings.setInternalStandard(selectedCompound.getId(), editIstd.getSelection());
				selectedCompound = settings.compound(selectedCompound.getId());
			}
			if(editMix != null && !editMix.isDisposed() && selectedCompound != null && !selectedCompound.isInternalStandard()) {
				settings.getMixGramsPerLiter().put(selectedCompound.getId(), mix);
				if(rf == null) {
					settings.getResponseFactors().remove(selectedCompound.getId());
				} else if(BaijiuCalibrationGate.isValidResponseFactor(settings, rf)) {
					settings.getResponseFactors().put(selectedCompound.getId(), rf);
				}
				if(editQuantify != null) {
					settings.setQuantified(selectedCompound.getId(), editQuantify.getSelection());
				}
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
		sample.setSampleNo(textField(sampleNo, ""));
		sample.setLiquorName(textField(liquorName, ""));
		sample.setBatchNo(textField(batchNo, ""));
		sample.setAbvPercent(retainedAbv);
		sample.setAnalyst(textField(analyst, ""));
		sample.setDateText(textField(dateText, ""));
		return sample;
	}

	private boolean collectAll() {

		try {
			double samplingRateHz = numberField(samplingHz, settings.getSamplingRateHz());
			double runtime = numberField(runTimeMin, settings.getRunTimeMin());
			double istdStockGramsPerLiter = numberField(istdStock, settings.getIstdStockGramsPerLiter());
			double mixIstdGramsPerLiter = numberField(mixIstd, settings.getMixIstdGramsPerLiter());
			double sampleVolumeMl = numberField(sampleMl, settings.getSampleVolumeMl());
			double istdVolumeMl = numberField(istdMl, settings.getIstdVolumeMl());
			double defaultWindowMin = numberField(windowMin, settings.getDefaultWindowMin());
			if(mixScale != null && !mixScale.isDisposed()) {
				parse(mixScale.getText());
			}
			settings.setMethodName(textField(methodName, settings.getMethodName()));
			settings.setColumnSummary(textField(columnSummary, settings.getColumnSummary()));
			settings.setOvenProgram(textField(ovenProgram, settings.getOvenProgram()));
			settings.setSamplingRateHz(samplingRateHz);
			settings.setRunTimeMin(runtime);
			settings.setIstdName(textField(istdName, settings.getIstdName()));
			settings.setIstdStockGramsPerLiter(istdStockGramsPerLiter);
			settings.setMixIstdGramsPerLiter(mixIstdGramsPerLiter);
			settings.setSampleVolumeMl(sampleVolumeMl);
			settings.setIstdVolumeMl(istdVolumeMl);
			settings.setDefaultWindowMin(defaultWindowMin);
			if(multiplierText != null && !multiplierText.isDisposed()) {
				settings.setConcentrationMultiplier(parse(multiplierText.getText()));
			}
			if(divisorText != null && !divisorText.isDisposed()) {
				settings.setConcentrationDivisor(parse(divisorText.getText()));
			}
			if(quantMethodCombo != null && !quantMethodCombo.isDisposed() && quantMethodCombo.getSelectionIndex() >= 0) {
				settings.setQuantitationMethod(QuantitationMethod.fromLabel(quantMethodCombo.getText()));
			}
			if(curveOrderCombo != null && !curveOrderCombo.isDisposed()) {
				settings.setCurveOrder(curveOrderCombo.getSelectionIndex() == 1 ? 2 : 1);
			}
			if(quantifyByHeightBox != null && !quantifyByHeightBox.isDisposed()) {
				settings.setQuantifyByHeight(quantifyByHeightBox.getSelection());
			}
			if(curveThroughOrigin != null && !curveThroughOrigin.isDisposed()) {
				settings.setCurveThroughOrigin(curveThroughOrigin.getSelection());
			}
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
				|| "\u5b9a\u91cf\u5e76\u5199\u56de\u5cf0\u8868".equals(title) //
				|| "\u8ba1\u7b97\u6821\u6b63\u56e0\u5b50".equals(title) //
				|| "\u7528\u6863\u8ba1\u7b97\u5de5\u4f5c\u66f2\u7ebf".equals(title);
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

	private void fillCalibrationTable() {

		if(calibrationTable == null || calibrationTable.isDisposed()) {
			return;
		}
		calibrationTable.removeAll();
		IChromatogram chromatogram = chromatogram();
		java.util.Map<String, MatchedPeak> matches = PeakMatcher.match(chromatogram == null ? java.util.List.of() : chromatogram.getPeaks(), settings);
		for(BaijiuCompound compound : settings.components()) {
			MatchedPeak match = matches.get(compound.getId());
			double area = match == null ? 0.0d : match.getArea();
			double rt = match == null ? settings.expectedRtMin(compound) : match.getRetentionTimeMin();
			double known = compound.isInternalStandard() ? settings.getMixIstdGramsPerLiter() : settings.mixGramsPerLiter(compound);
			Double rf = settings.responseFactor(compound.getId());
			TableItem item = new TableItem(calibrationTable, SWT.NONE);
			item.setData(compound);
			item.setText(new String[]{settings.displayName(compound), format(rt, 3), format(area, 1), format(known, 4), rf == null ? "-" : format(rf, 6)});
		}
		fillArchiveTable();
		if(calibrationTable.getItemCount() > 0 && calibrationTable.getSelectionIndex() < 0) {
			calibrationTable.setSelection(0);
			loadKnownConcentration();
		}
	}

	private void loadKnownConcentration() {

		if(knownConcentration == null || knownConcentration.isDisposed() || calibrationTable == null) {
			return;
		}
		TableItem[] selected = calibrationTable.getSelection();
		if(selected.length == 0 || !(selected[0].getData() instanceof BaijiuCompound compound)) {
			return;
		}
		double known = compound.isInternalStandard() ? settings.getMixIstdGramsPerLiter() : settings.mixGramsPerLiter(compound);
		knownConcentration.setText(format(known, 4));
	}

	private void writeKnownConcentration(Shell shell) {

		if(calibrationTable == null || knownConcentration == null) {
			return;
		}
		TableItem[] selected = calibrationTable.getSelection();
		if(selected.length == 0 || !(selected[0].getData() instanceof BaijiuCompound compound)) {
			setStatus("\u5148\u9009\u4e00\u884c\u7ec4\u5206");
			return;
		}
		try {
			double grams = parse(knownConcentration.getText());
			if(!Double.isFinite(grams) || grams < 0.0d) {
				throw new IllegalArgumentException("\u6d53\u5ea6\u5fc5\u987b\u5927\u4e8e\u7b49\u4e8e 0");
			}
			if(compound.isInternalStandard()) {
				settings.setMixIstdGramsPerLiter(grams);
			} else {
				settings.getMixGramsPerLiter().put(compound.getId(), grams);
			}
			fillCalibrationTable();
			setStatus(settings.displayName(compound) + " \u5df2\u77e5\u6d53\u5ea6\u5df2\u5199\u5165");
		} catch(IllegalArgumentException e) {
			setStatus("\u6d53\u5ea6\u65e0\u6548\uff1a" + e.getMessage());
			warn(shell, "\u6d53\u5ea6\u65e0\u6548\uff1a" + e.getMessage());
		}
	}

	private void archiveStandardPoint() {

		if(!collectAll()) {
			return;
		}
		IChromatogram chromatogram = chromatogram();
		java.util.Map<String, MatchedPeak> matches = PeakMatcher.match(chromatogram == null ? java.util.List.of() : chromatogram.getPeaks(), settings);
		MatchedPeak istd = settings.internalStandard() == null ? null : matches.get(settings.internalStandard().getId());
		double istdResponse = istd == null ? Double.NaN : BaijiuAnalysisEngine.responseOf(istd.getPeak(), settings);
		java.util.List<QuantResultArchive.Row> rows = new java.util.ArrayList<>();
		for(BaijiuCompound compound : settings.components()) {
			if(compound.isInternalStandard()) {
				continue;
			}
			MatchedPeak match = matches.get(compound.getId());
			double area = match == null ? 0.0d : match.getArea();
			double response = match == null ? 0.0d : BaijiuAnalysisEngine.responseOf(match.getPeak(), settings);
			double curveResponse = response;
			if(settings.internalStandard() != null && istdResponse > 0.0d) {
				curveResponse = (response / istdResponse) * settings.getMixIstdGramsPerLiter();
			}
			double known = settings.mixGramsPerLiter(compound);
			double rf = settings.internalStandard() == null ? ExternalStandardMath.responseFactor(known, response) : InternalStandardMath.responseFactor(known, settings.getMixIstdGramsPerLiter(), istdResponse, response);
			rows.add(new QuantResultArchive.Row(compound.getId(), settings.displayName(compound), area, Double.NaN, rf, known, curveResponse));
		}
		String reason = QuantResultArchive.store(chromatogramLabel(), rows);
		fillArchiveTable();
		setStatus(reason.isEmpty() ? "\u5df2\u5b58\u6863 " + QuantResultArchive.size() : reason);
	}

	private void archiveCurrentResult() {

		if(lastResult == null || !lastResult.isSuccess() || lastResult.getRows().isEmpty()) {
			setStatus("\u5148\u5b9a\u91cf\uff0c\u518d\u5b58\u6863\u3002");
			return;
		}
		java.util.List<QuantResultArchive.Row> rows = new java.util.ArrayList<>();
		for(BaijiuQuantRow row : lastResult.getRows()) {
			if(row.getCompound().isInternalStandard()) {
				continue;
			}
			Double rf = row.getResponseFactor();
			Double concentration = row.getConcentrationGL();
			rows.add(new QuantResultArchive.Row(row.getCompound().getId(), settings.displayName(row.getCompound()), row.getArea(), Double.NaN, rf == null ? Double.NaN : rf, concentration == null ? Double.NaN : concentration, row.getArea()));
		}
		String reason = QuantResultArchive.store(chromatogramLabel(), rows);
		setStatus(reason.isEmpty() ? "\u5df2\u5b58\u6863 " + QuantResultArchive.size() : reason);
	}

	private void averageArchiveIntoTable() {

		java.util.List<QuantResultArchive.Row> average = QuantResultArchive.average();
		if(average.isEmpty()) {
			setStatus("\u6863\u662f\u7a7a\u7684\u3002");
			return;
		}
		if(resultTable == null || resultTable.isDisposed()) {
			setStatus("\u5f53\u524d\u9875\u6ca1\u6709\u7ed3\u679c\u8868\u3002\u8bf7\u6253\u5f00\u8981\u5199\u5165\u7684\u8c31\u56fe\u540e\u518d\u53d6\u5e73\u5747\u6863\u3002");
			return;
		}
		resultTable.removeAll();
		boolean compact = resultTable.getColumnCount() <= 5;
		for(QuantResultArchive.Row row : average) {
			TableItem item = new TableItem(resultTable, SWT.NONE);
			if(compact) {
				item.setText(new String[]{row.getName(), "-", finite(row.getArea(), 1), finite(row.getResponseFactor(), 4), finite(row.getConcentration(), 4)});
			} else {
				item.setText(new String[]{row.getName(), "-", "-", finite(row.getArea(), 1), finite(row.getResponseFactor(), 4), finite(row.getConcentration(), 4), "\u5e73\u5747\u6863"});
			}
		}
		setStatus("\u5df2\u53d6 " + QuantResultArchive.size() + " \u6863\u7684\u5e73\u5747\u503c\u3002");
	}

	private void clearSelectedArchive() {

		int index = archiveTable == null ? -1 : archiveTable.getSelectionIndex();
		int sheet = index < 0 ? QuantResultArchive.size() - 1 : sheetIndex(index);
		String reason = QuantResultArchive.remove(sheet);
		fillArchiveTable();
		setStatus(reason.isEmpty() ? "\u5df2\u6e05\u9664\u9009\u4e2d\u6863\u3002" : reason);
	}

	private int sheetIndex(int rowIndex) {

		int cursor = 0;
		for(int sheet = 0; sheet < QuantResultArchive.size(); sheet++) {
			int count = Math.max(1, QuantResultArchive.sheets().get(sheet).getRows().size());
			if(rowIndex < cursor + count) {
				return sheet;
			}
			cursor += count;
		}
		return QuantResultArchive.size() - 1;
	}

	private void fillArchiveTable() {

		if(archiveTable == null || archiveTable.isDisposed()) {
			return;
		}
		archiveTable.removeAll();
		int index = 1;
		for(QuantResultArchive.Sheet sheet : QuantResultArchive.sheets()) {
			for(QuantResultArchive.Row row : sheet.getRows()) {
				TableItem item = new TableItem(archiveTable, SWT.NONE);
				item.setText(new String[]{Integer.toString(index), sheet.getSource(), row.getName(), finite(row.getConcentration(), 4), finite(row.getResponse(), 4), finite(row.getResponseFactor(), 4)});
			}
			index++;
		}
	}

	private void fitCurvesFromArchive(Shell shell) {

		if(!collectAll()) {
			return;
		}
		if(QuantResultArchive.size() == 0) {
			setStatus("\u5148\u628a\u6807\u51c6\u70b9\u5b58\u6863\u3002");
			return;
		}
		StringBuilder text = new StringBuilder();
		int fitted = 0;
		WorkingCurve drawn = null;
		double[] drawnX = new double[0];
		double[] drawnY = new double[0];
		for(BaijiuCompound compound : settings.components()) {
			if(compound.isInternalStandard()) {
				continue;
			}
			java.util.List<Double> x = new java.util.ArrayList<>();
			java.util.List<Double> y = new java.util.ArrayList<>();
			for(QuantResultArchive.Sheet sheet : QuantResultArchive.sheets()) {
				for(QuantResultArchive.Row row : sheet.getRows()) {
					if(compound.getId().equals(row.getComponentId()) && Double.isFinite(row.getConcentration()) && Double.isFinite(row.getResponse())) {
						x.add(row.getConcentration());
						y.add(row.getResponse());
					}
				}
			}
			double[] xx = new double[x.size()];
			double[] yy = new double[y.size()];
			for(int i = 0; i < xx.length; i++) {
				xx[i] = x.get(i);
				yy[i] = y.get(i);
			}
			WorkingCurve curve = WorkingCurve.fit(xx, yy, settings.getCurveOrder(), settings.isCurveThroughOrigin());
			if(!curve.isValid()) {
				warn(shell, settings.displayName(compound) + "\uff1a" + curve.getMessage());
				setStatus(curve.getMessage());
				return;
			}
			settings.getWorkingCurves().put(compound.getId(), curve);
			drawn = curve;
			drawnX = xx;
			drawnY = yy;
			if(text.length() > 0) {
				text.append("\n");
			}
			text.append(settings.displayName(compound)).append("\uff1a").append(curve.equation());
			fitted++;
		}
		BaijiuPreferences.saveMethod(settings);
		if(curveEquation != null && !curveEquation.isDisposed()) {
			curveEquation.setText(text.toString());
		}
		if(curveCanvas != null && !curveCanvas.isDisposed()) {
			double[] plotY = drawnY.clone();
			if(drawn != null && Double.isFinite(drawn.getBlankResponse())) {
				for(int i = 0; i < plotY.length; i++) {
					if(Double.isFinite(plotY[i])) {
						plotY[i] = plotY[i] - drawn.getBlankResponse();
					}
				}
			}
			curveCanvas.show(drawn, drawnX, plotY);
		}
		setStatus("\u5df2\u8ba1\u7b97 " + fitted + " \u6761\u5de5\u4f5c\u66f2\u7ebf\u5e76\u5199\u5165\u65b9\u6cd5\u3002");
	}

	private void openJointCalculation(Shell shell) {

		if(!collectAll()) {
			return;
		}
		java.util.List<ChromatogramBridge.OpenChromatogram> open = ChromatogramBridge.listOpen(partService);
		if(open.isEmpty() && chromatogram() != null) {
			open = java.util.List.of(new ChromatogramBridge.OpenChromatogram(chromatogramLabel(), chromatogramSelection));
		}
		if(open.isEmpty()) {
			warn(shell, "\u6ca1\u6709\u6253\u5f00\u7684\u8c31\u56fe\u3002");
			return;
		}
		BaijiuJointCalculationDialog.open(shell, settings, open);
		fillCalibrationTable();
		fillMethodTable();
	}

	private String chromatogramLabel() {

		String label = headerChromatogram == null || headerChromatogram.isDisposed() ? "" : headerChromatogram.getText();
		if(label == null || label.isBlank() || label.endsWith("\u672a\u6253\u5f00")) {
			return "\u5f53\u524d\u8c31\u56fe";
		}
		return label;
	}

	private static String finite(double value, int decimals) {

		return Double.isFinite(value) ? format(value, decimals) : "-";
	}

	private static void setField(Text text, String value) {

		if(text == null || text.isDisposed()) {
			return;
		}
		text.setText(value == null ? "" : value);
	}

	private static String textField(Text text, String fallback) {

		if(text == null || text.isDisposed()) {
			return fallback == null ? "" : fallback;
		}
		return text.getText();
	}

	private double numberField(Text text, double fallback) {

		if(text == null || text.isDisposed()) {
			return fallback;
		}
		return parse(text.getText());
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
