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

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import org.eclipse.core.runtime.Platform;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.FrameworkUtil;

/**
 * Soft OSGi host for plant-home SWT panels. Branding must not
 * {@code Require-Bundle} temperature.ui / baijiu.ui (cycle). Panels are
 * loaded with {@code Bundle.loadClass} so their own bundle class loader
 * resolves MainView / sequence types. Failures paint a white-on-dark Label
 * instead of a blank gray client.
 */
public final class BaijiuHomePanels {

	public static final String TEMPERATURE_BUNDLE_ID = "net.openchrom.xxd.control.supplier.temperature.ui";
	public static final String TEMPERATURE_PANEL_TYPE = "net.openchrom.xxd.control.supplier.temperature.ui.swt.TemperatureControlPanel";
	public static final String BAIJIU_BUNDLE_ID = "net.openchrom.xxd.processor.supplier.baijiu.ui";
	public static final String SEQUENCE_COMPOSITE_TYPE = "net.openchrom.xxd.processor.supplier.baijiu.ui.shell.BaijiuSequenceComposite";
	public static final String SEQUENCE_ACCESS_TYPE = "net.openchrom.xxd.processor.supplier.baijiu.ui.sequence.InjectionSequenceAccess";
	public static final String ANALYSIS_SHELL_TYPE = "net.openchrom.xxd.processor.supplier.baijiu.ui.shell.BaijiuAnalysisShell";
	public static final String WORKBENCH_PART_TYPE = "net.openchrom.xxd.processor.supplier.baijiu.ui.parts.BaijiuWorkbenchPart";
	public static final String INTEGRATION_SHELL_TYPE = "net.openchrom.xxd.processor.supplier.baijiu.ui.shell.BaijiuIntegrationShell";
	public static final String WIZARD_TYPE = "net.openchrom.xxd.processor.supplier.baijiu.ui.wizards.BaijiuWorkflowWizard";
	public static final String BATCH_SHELL_TYPE = "net.openchrom.xxd.processor.supplier.baijiu.ui.shell.BaijiuBatchShell";
	public static final String PARALLEL_SHELL_TYPE = "net.openchrom.xxd.processor.supplier.baijiu.ui.shell.BaijiuParallelShell";
	public static final String BATCH_RESULTS_SHELL_TYPE = "net.openchrom.xxd.processor.supplier.baijiu.ui.shell.BaijiuSequenceResultsShell";
	public static final String REPORT_SHELL_TYPE = "net.openchrom.xxd.processor.supplier.baijiu.ui.shell.BaijiuReportShell";
	public static final String CHROMATOGRAM_BRIDGE_TYPE = "net.openchrom.xxd.processor.supplier.baijiu.ui.ChromatogramBridge";
	public static final String CHROMATOGRAM_EMPTY_TITLE = "谱图/采集";
	public static final String CHROMATOGRAM_EMPTY_HINT = "尚未打开色谱图。点击「打开色谱图」或工具栏「打开谱图」打开谱图。";
	/** Marks the launch pane so a later restore does not rebuild it. */
	static final String BLANK_PANE = "baijiu.blankChromatogram";

	private BaijiuHomePanels() {

	}

	public static void createTemperaturePanel(Composite parent) {

		try {
			prepare(parent);
			newComposite(loadBundleClass(TEMPERATURE_BUNDLE_ID, TEMPERATURE_PANEL_TYPE), parent, SWT.NONE);
			layout(parent);
		} catch(Throwable t) {
			showError(parent, t);
		}
	}

	/**
	 * Ask the live GC console to show an engineer page
	 * ({@code COLUMN_OVEN}, {@code DETECTOR}, {@code AUX_PID}, {@code PARAMETERS}).
	 * If the panel is not built yet, the request is kept and applied when the
	 * console is created. Returns false when the temperature bundle is missing.
	 */
	/**
	 * Password gate for engineer mode. Cancel and a missing temperature
	 * bundle are denied. This does not open the remote-control panel.
	 */
	public static boolean grantEngineerEntry(org.eclipse.swt.widgets.Shell shell) {

		return Boolean.TRUE.equals(invokeEngineer("grantEntry", shell));
	}

	public static void lockEngineer() {

		invokeEngineer("lockForExit", null);
	}

	public static boolean openEngineerPage(org.eclipse.swt.widgets.Shell shell, String page) {

		try {
			Class<?> type = loadBundleClass(TEMPERATURE_BUNDLE_ID, "net.openchrom.xxd.control.supplier.temperature.ui.engineering.WorkstationEngineerAuth");
			Method open = type.getMethod("openPage", org.eclipse.swt.widgets.Shell.class, String.class);
			return Boolean.TRUE.equals(open.invoke(null, shell, page));
		} catch(Throwable t) {
			return false;
		}
	}

	private static Object invokeEngineer(String method, org.eclipse.swt.widgets.Shell shell) {

		try {
			Class<?> type = loadBundleClass(TEMPERATURE_BUNDLE_ID, "net.openchrom.xxd.control.supplier.temperature.ui.engineering.WorkstationEngineerAuth");
			if(shell == null && "lockForExit".equals(method)) {
				type.getMethod(method).invoke(null);
				return Boolean.TRUE;
			}
			Method grant = type.getMethod(method, org.eclipse.swt.widgets.Shell.class);
			return grant.invoke(null, shell);
		} catch(Throwable t) {
			return Boolean.FALSE;
		}
	}

	public static boolean showTemperaturePage(String page) {

		if(page == null || page.isBlank()) {
			return false;
		}
		try {
			Class<?> type = loadBundleClass(TEMPERATURE_BUNDLE_ID, TEMPERATURE_PANEL_TYPE);
			Method show = type.getMethod("showEngineerPage", String.class);
			Object result = show.invoke(null, page);
			return Boolean.TRUE.equals(result);
		} catch(Throwable t) {
			return false;
		}
	}

	public static void createSequenceComposite(Composite parent) {

		try {
			prepare(parent);
			String missing = sequenceMissingMessage();
			if(missing != null) {
				showMessage(parent, missing);
				return;
			}
			newComposite(loadBundleClass(BAIJIU_BUNDLE_ID, SEQUENCE_COMPOSITE_TYPE), parent, SWT.NONE);
			layout(parent);
		} catch(Throwable t) {
			showError(parent, t);
		}
	}

	public static void createAnalysisPage(Composite parent, Object partService, String page) {

		try {
			prepare(parent);
			Class<?> shellType = loadBundleClass(BAIJIU_BUNDLE_ID, ANALYSIS_SHELL_TYPE);
			Object selection = resolveChromatogramSelection(partService);
			Method createIn = findCreateIn(shellType, 4);
			if(createIn == null) {
				throw new IllegalStateException("未找到按页嵌入的分析方法。");
			}
			createIn.invoke(null, parent, selection, partService, page);
			layout(parent);
		} catch(Throwable t) {
			showError(parent, t);
		}
	}

	public static void createAnalysisShell(Composite parent, Object partService) {

		try {
			prepare(parent);
			Class<?> shellType = loadBundleClass(BAIJIU_BUNDLE_ID, ANALYSIS_SHELL_TYPE);
			Object selection = resolveChromatogramSelection(partService);
			Method createIn = findCreateIn(shellType, 3);
			if(createIn == null) {
				throw new IllegalStateException("未找到 BaijiuAnalysisShell.createIn(Composite, …)。");
			}
			createIn.invoke(null, parent, selection, partService);
			layout(parent);
		} catch(Throwable t) {
			showError(parent, t);
		}
	}

	public static void selectAnalysisTab(Composite parent, int index) {

		if(parent == null || parent.isDisposed()) {
			return;
		}
		selectTab(parent, Math.max(0, index));
	}

	private static boolean selectTab(Control control, int index) {

		if(control == null || control.isDisposed()) {
			return false;
		}
		if(control instanceof org.eclipse.swt.custom.CTabFolder tabs) {
			int count = tabs.getItemCount();
			if(count > 0) {
				tabs.setSelection(Math.min(index, count - 1));
				return true;
			}
		}
		if(control instanceof Composite composite) {
			for(Control child : composite.getChildren()) {
				if(selectTab(child, index)) {
					return true;
				}
			}
		}
		return false;
	}

	public static void createWorkbenchPanel(Composite parent, Object partService, Object modelService, Object application, Object context) {

		try {
			prepare(parent);
			Class<?> partType = loadBundleClass(BAIJIU_BUNDLE_ID, WORKBENCH_PART_TYPE);
			Method createIn = findCreateIn(partType, 5);
			if(createIn == null) {
				throw new IllegalStateException("未找到 BaijiuWorkbenchPart.createIn(Composite, …)。");
			}
			createIn.invoke(null, parent, partService, modelService, application, context);
			layout(parent);
		} catch(Throwable t) {
			showError(parent, t);
		}
	}

	public static void createIntegrationPanel(Composite parent, Object partService) {

		invokeCreateIn(parent, INTEGRATION_SHELL_TYPE, 2, partService);
	}

	public static void createWizardPanel(Composite parent, Object partService) {

		invokeCreateIn(parent, WIZARD_TYPE, 2, partService);
	}

	public static void createBatchResultsPanel(Composite parent) {

		invokeCreateIn(parent, BATCH_RESULTS_SHELL_TYPE, 1);
	}

	public static void createSimpleBatchPanel(Composite parent) {

		invokeCreateIn(parent, BATCH_SHELL_TYPE, 1);
	}

	public static void createParallelPanel(Composite parent) {

		invokeCreateIn(parent, PARALLEL_SHELL_TYPE, 1);
	}

	public static void createReportPanel(Composite parent, Object partService) {

		invokeCreateIn(parent, REPORT_SHELL_TYPE, 2, partService);
	}

	private static void invokeCreateIn(Composite parent, String typeName, int parameterCount, Object... extra) {

		try {
			prepare(parent);
			Class<?> type = loadBundleClass(BAIJIU_BUNDLE_ID, typeName);
			Method createIn = findCreateIn(type, parameterCount);
			if(createIn == null) {
				throw new IllegalStateException("未找到 " + typeName + ".createIn(Composite, …)。");
			}
			if(parameterCount == 1) {
				createIn.invoke(null, parent);
			} else {
				createIn.invoke(null, parent, extra.length > 0 ? extra[0] : null);
			}
			layout(parent);
		} catch(Throwable t) {
			showError(parent, t);
		}
	}

	public static void createChromatogramEmptyState(Composite parent) {

		createChromatogramEmptyState(parent, false);
	}

	/**
	 * Launch and “no file open” stay a blank pane. Axes and grid appear only
	 * after a chromatogram file is opened or acquisition starts. Does not
	 * paint {@link #CHROMATOGRAM_EMPTY_HINT}.
	 *
	 * @param hostProvidesTitle
	 *            retained for callers; the body is blank either way
	 */
	public static void createChromatogramEmptyState(Composite parent, boolean hostProvidesTitle) {

		if(parent == null || parent.isDisposed()) {
			return;
		}
		try {
			showEmptyChromatogramFrame(parent);
			if(!hostProvidesTitle) {
				layout(parent);
			}
		} catch(Throwable t) {
			showError(parent, t);
		}
	}

	/**
	 * Clean white area. No axis titles, ticks, or grid. If that pane is
	 * already showing, leave it so a later restore does not flash a plot.
	 */
	static void showEmptyChromatogramFrame(Composite parent) {

		if(parent == null || parent.isDisposed() || hasBlankPane(parent)) {
			return;
		}
		disposeChildren(parent);
		parent.setLayout(new FillLayout());
		parent.setBackground(parent.getDisplay().getSystemColor(SWT.COLOR_WHITE));
		Composite blank = new Composite(parent, SWT.NONE);
		blank.setData(BLANK_PANE, Boolean.TRUE);
		blank.setBackground(parent.getBackground());
		layout(parent);
	}

	private static boolean hasBlankPane(Composite parent) {

		Control[] children = parent.getChildren();
		if(children == null) {
			return false;
		}
		for(Control child : children) {
			if(child != null && !child.isDisposed() && Boolean.TRUE.equals(child.getData(BLANK_PANE))) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Replaces the 谱图/采集 empty-state labels with a ChemClipse CSD editor
	 * widget. FillLayout so the chart occupies the whole tab client; leftover
	 * empty-state children are disposed (hidden children still take space).
	 */
	public static void hostEditor(Composite home, Object editorWidget) {

		if(home == null || home.isDisposed()) {
			return;
		}
		Control editor = editorWidget instanceof Control control && !control.isDisposed() ? control : null;
		if(editor == null) {
			return;
		}
		Control[] children = home.getChildren();
		if(children != null) {
			for(Control child : children) {
				if(child == null || child.isDisposed() || child == editor) {
					continue;
				}
				if(editor != null && (isAncestor(editor, child) || isAncestor(child, editor))) {
					continue;
				}
				if(!(child instanceof Label) && !isWrapHost(child)) {
					continue;
				}
				try {
					child.dispose();
				} catch(RuntimeException | LinkageError e) {
					// already gone
				}
			}
		}
		home.setLayout(new FillLayout());
		if(editor != null && editor.getParent() != home) {
			try {
				editor.setParent(home);
			} catch(RuntimeException | LinkageError e) {
				// SWT may reject some reparents
			}
		}
		if(editor != null) {
			editor.setVisible(true);
			if(editor instanceof Composite composite && !composite.isDisposed()) {
				composite.layout(true, true);
			}
		}
		layout(home);
	}

	public static boolean isAncestor(Control child, Control ancestor) {

		Control walk = child;
		while(walk != null) {
			if(walk == ancestor) {
				return true;
			}
			walk = walk.getParent();
		}
		return false;
	}

	public static void showError(Composite parent, Throwable t) {

		showMessage(parent, formatThrowable(t));
	}

	static Class<?> loadBundleClass(String bundleId, String type) throws Exception {

		Bundle bundle = requireBundle(bundleId);
		try {
			return bundle.loadClass(type);
		} catch(Throwable t) {
			throw new IllegalStateException("无法从插件 " + bundleId + " 加载 " + type + "。", t);
		}
	}

	static Bundle requireBundle(String bundleId) throws Exception {

		Bundle bundle = resolveBundle(bundleId);
		if(bundle == null) {
			throw new IllegalStateException("未安装或未解析插件 " + bundleId + "（Platform.getBundle / FrameworkUtil）。");
		}
		int state = bundle.getState();
		if(state != Bundle.ACTIVE && state != Bundle.STARTING) {
			bundle.start(Bundle.START_TRANSIENT);
		}
		return bundle;
	}

	static Bundle resolveBundle(String bundleId) {

		if(bundleId == null || bundleId.isBlank()) {
			return null;
		}
		try {
			if(Platform.isRunning()) {
				Bundle bundle = Platform.getBundle(bundleId);
				if(bundle != null) {
					return bundle;
				}
			}
		} catch(Throwable ignored) {
			// PDE/JUnit without Equinox: try FrameworkUtil
		}
		try {
			Bundle self = FrameworkUtil.getBundle(BaijiuHomePanels.class);
			if(self != null) {
				BundleContext context = self.getBundleContext();
				if(context != null) {
					for(Bundle candidate : context.getBundles()) {
						if(candidate != null && bundleId.equals(candidate.getSymbolicName())) {
							return candidate;
						}
					}
				}
			}
		} catch(Throwable ignored) {
			// headless tests
		}
		return null;
	}

	static String sequenceMissingMessage() {

		try {
			Class<?> access = loadBundleClass(BAIJIU_BUNDLE_ID, SEQUENCE_ACCESS_TYPE);
			Method available = access.getMethod("isAvailable");
			Object raw = available.invoke(null);
			if(Boolean.FALSE.equals(raw)) {
				Method message = access.getMethod("missingMessage");
				Object text = message.invoke(null);
				if(text instanceof String s && !s.isBlank()) {
					return s;
				}
				return "进样序列不可用。未启用气相色谱控制台。";
			}
			return null;
		} catch(Throwable t) {
			return null;
		}
	}

	static Object resolveChromatogramSelection(Object partService) {

		if(partService == null) {
			return null;
		}
		try {
			Class<?> bridge = loadBundleClass(BAIJIU_BUNDLE_ID, CHROMATOGRAM_BRIDGE_TYPE);
			for(Method method : bridge.getMethods()) {
				if(!"resolve".equals(method.getName()) || method.getParameterCount() != 1) {
					continue;
				}
				if(method.getParameterTypes()[0].isInstance(partService)) {
					return method.invoke(null, partService);
				}
			}
		} catch(Throwable ignored) {
			// analysis UI still opens without a live chromatogram
		}
		return null;
	}

	static Method findCreateIn(Class<?> type) {

		return findCreateIn(type, 3);
	}

	static Method findCreateIn(Class<?> type, int parameterCount) {

		if(type == null || parameterCount < 1) {
			return null;
		}
		for(Method method : type.getMethods()) {
			if("createIn".equals(method.getName()) && method.getParameterCount() == parameterCount) {
				Class<?>[] types = method.getParameterTypes();
				if(Composite.class.isAssignableFrom(types[0])) {
					return method;
				}
			}
		}
		return null;
	}

	static Object newComposite(Class<?> type, Composite parent, int style) throws Exception {

		Constructor<?> ctor = type.getConstructor(Composite.class, int.class);
		try {
			return ctor.newInstance(parent, style);
		} catch(InvocationTargetException e) {
			Throwable cause = e.getCause() != null ? e.getCause() : e;
			if(cause instanceof Exception ex) {
				throw ex;
			}
			if(cause instanceof Error error) {
				throw error;
			}
			throw e;
		}
	}

	static String formatThrowable(Throwable t) {

		if(t == null) {
			return "Unknown error";
		}
		Throwable walk = unwrap(t);
		String type = walk.getClass().getName();
		String message = walk.getMessage();
		if(message == null || message.isBlank()) {
			return type;
		}
		return type + ": " + message;
	}

	private static Throwable unwrap(Throwable t) {

		Throwable walk = t;
		int guard = 0;
		while(walk != null && guard++ < 8) {
			Throwable cause = walk.getCause();
			if(cause == null || cause == walk) {
				break;
			}
			if(walk instanceof InvocationTargetException || walk instanceof ExceptionInInitializerError) {
				walk = cause;
				continue;
			}
			break;
		}
		return walk;
	}

	private static void prepare(Composite parent) {

		if(parent == null || parent.isDisposed()) {
			throw new IllegalStateException("Part parent Composite is missing.");
		}
		parent.setLayout(new FillLayout());
	}

	private static void layout(Composite parent) {

		if(parent != null && !parent.isDisposed()) {
			parent.layout(true, true);
		}
	}

	private static void showMessage(Composite parent, String text) {

		if(parent == null || parent.isDisposed()) {
			return;
		}
		try {
			disposeChildren(parent);
			parent.setLayout(new GridLayout(1, false));
			Label label = wrapLabel(parent, text == null || text.isBlank() ? "厂工作台面板不可用。" : text, true);
			applyDarkReadable(parent, label);
			parent.layout(true, true);
		} catch(Throwable ignored) {
			// last resort: do not crash the workbench renderer
		}
	}

	private static void disposeChildren(Composite parent) {

		Control[] children = parent.getChildren();
		if(children == null) {
			return;
		}
		for(Control child : children) {
			if(child != null && !child.isDisposed()) {
				child.dispose();
			}
		}
	}

	private static Label wrapLabel(Composite parent, String text, boolean grabVertical) {

		Composite host = new Composite(parent, SWT.NONE);
		host.setLayout(new FillLayout());
		host.setLayoutData(wrapFill(grabVertical));
		Label label = new Label(host, SWT.WRAP);
		label.setText(text == null ? "" : text);
		return label;
	}

	private static boolean isWrapHost(Control control) {

		return control instanceof Composite composite && composite.getLayout() instanceof FillLayout;
	}

	private static GridData wrapFill(boolean grabVertical) {

		GridData data = new GridData(SWT.FILL, grabVertical ? SWT.FILL : SWT.CENTER, true, grabVertical);
		data.widthHint = 1;
		return data;
	}

	private static void applyDarkReadable(Composite parent, Label label) {

		Display display = parent.getDisplay();
		if(display == null || display.isDisposed()) {
			return;
		}
		label.setForeground(display.getSystemColor(SWT.COLOR_WHITE));
		label.setBackground(display.getSystemColor(SWT.COLOR_DARK_GRAY));
		parent.setBackground(display.getSystemColor(SWT.COLOR_DARK_GRAY));
		Composite host = label.getParent();
		if(host != null && host != parent && !host.isDisposed()) {
			host.setBackground(display.getSystemColor(SWT.COLOR_DARK_GRAY));
		}
	}

}
