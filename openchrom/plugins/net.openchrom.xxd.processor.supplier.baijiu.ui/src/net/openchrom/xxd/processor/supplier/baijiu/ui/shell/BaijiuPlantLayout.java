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

import java.util.HashMap;
import java.util.Map;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.layout.RowLayout;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Layout;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.TabFolder;
import org.eclipse.swt.widgets.TabItem;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;

/**
 * Plant-operator SWT sizes for the Baijiu FID workstation. Short numerics
 * stay modest ({@code widthHint}, no grab); wide compound tables keep native
 * H_SCROLL instead of stretching the parent until columns clip.
 */
public final class BaijiuPlantLayout {

	/** Short numeric field: relative deviation, sample volume. */
	public static final int ABV = 72;
	/** 采样 Hz / 跑样 min / RT 窗 / 温度 / 体积. */
	public static final int NUMERIC = 84;
	public static final int PERSON = 120;
	public static final int AROMA = 128;
	public static final int DATE = 112;
	public static final int SAMPLE_ID = 168;
	public static final int SAMPLE_NAME = 200;
	public static final int ISTD_NAME = 140;
	/** 方法名、报告标题、单位名称. */
	public static final int METHOD = 280;
	public static final int METHOD_MAX = 360;
	/** 色谱柱等中等长度技术描述. */
	public static final int COLUMN_TEXT = 360;
	/** 备注 / 程序升温. Wider than a name, not the whole sash. */
	public static final int NOTES = 480;
	public static final int GAS = 96;
	public static final int COMPOUND_NAME = 140;
	public static final int TYPE = 112;
	/** Last-column ceiling. Wider content stays reachable by horizontal scroll. */
	public static final int COLUMN_MAX = 240;
	/**
	 * Fixed width of the right-hand action column. Wide enough for the longest
	 * plant label (演示三点 / 从当前谱图添加校正点) without eating the table.
	 */
	public static final int RAIL = 248;

	private static final int FILL = 0;
	private static final int INK = 1;
	private static final int ACCENT = 2;
	private static final String FLEX_KEY = "baijiu.flex";
	private static final String EXPLICIT_WIDTH = "baijiu.explicitWidth";
	private static final String USER_SIZED = "baijiu.userSized";
	private static final String CONTENT_GEN = "baijiu.contentGen";
	private static final String FITTING = "baijiu.fitting";

	private static final Map<Display, Color[]> PALETTE = new HashMap<>();

	private BaijiuPlantLayout() {

	}

	public static GridData fixed(int widthHint) {

		GridData data = new GridData(SWT.LEFT, SWT.CENTER, false, false);
		data.widthHint = widthHint;
		return data;
	}

	/**
	 * Longer plant fields (方法名 / 柱型号 / 单位 / 标题): modest cap, never grab
	 * the full sash. SWT has no maxWidth; {@code grabExcess=false} is the cap.
	 */
	public static GridData fillHint(int widthHint) {

		return fixed(widthHint);
	}

	public static GridData remarks() {

		GridData data = new GridData(SWT.LEFT, SWT.FILL, false, false);
		data.heightHint = 64;
		data.widthHint = NOTES;
		return data;
	}

	public static GridData tableFill(int heightHint) {

		GridData data = new GridData(SWT.FILL, SWT.FILL, true, true);
		data.widthHint = 1;
		data.heightHint = heightHint > 0 ? heightHint : 160;
		return data;
	}

	/**
	 * Task-page table band. Height stays with the rows. Width is rewritten
	 * by {@link #fillTrailingColumn(Table)} to the real columns, not the page.
	 */
	public static GridData tableBand(int heightHint) {

		GridData data = new GridData(SWT.LEFT, SWT.FILL, false, false);
		data.widthHint = 1;
		data.heightHint = heightHint > 0 ? heightHint : 148;
		return data;
	}

	public static GridData wrapHint() {

		GridData data = new GridData(SWT.FILL, SWT.CENTER, true, false);
		data.widthHint = 1;
		return data;
	}

	/**
	 * Preferred size used when a plant page is asked {@code SWT.DEFAULT}.
	 * GTK TabFolder otherwise sizes the left sash to wide tables / Text and
	 * clips with no scrollbar.
	 */
	public static Point clientPreferred(int wHint, int hHint) {

		return new Point(wHint == SWT.DEFAULT ? 1 : wHint, hHint == SWT.DEFAULT ? 1 : hHint);
	}

	/**
	 * Makes {@code parent} report a 1×1 preferred size and lay children out
	 * to the real sash / tab client. Use as the first layout on a home-tab
	 * host so the left page can scroll instead of clipping.
	 */
	public static void fillClient(Composite parent) {

		if(parent == null || parent.isDisposed()) {
			return;
		}
		parent.setLayout(new ClientFillLayout());
	}

	/**
	 * GridLayout page whose host reports a compact preferred size (header +
	 * inner TabFolder pattern used by 白酒分析).
	 */
	public static Composite pageBody(Composite parent) {

		if(parent == null || parent.isDisposed()) {
			return parent;
		}
		fillClient(parent);
		Composite root = compact(parent);
		GridLayout layout = new GridLayout(1, false);
		layout.marginWidth = 8;
		layout.marginHeight = 6;
		layout.verticalSpacing = 6;
		root.setLayout(layout);
		cardSurface(root);
		return root;
	}

	public static Composite scrollBody(Composite parent) {

		if(parent == null || parent.isDisposed()) {
			return parent;
		}
		fillClient(parent);
		ScrolledComposite scroll = scrolled(parent);
		Composite body = new Composite(scroll, SWT.NONE);
		GridLayout layout = new GridLayout(1, false);
		layout.marginWidth = 8;
		layout.marginHeight = 6;
		layout.verticalSpacing = 6;
		body.setLayout(layout);
		scroll.setContent(body);
		cardSurface(scroll);
		cardSurface(body);
		bindMinSize(scroll, body);
		return body;
	}

	public static ScrolledComposite wrapVertical(Composite parent) {

		ScrolledComposite scroll = scrolled(parent);
		if(parent != null && parent.getLayout() instanceof GridLayout) {
			scroll.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		}
		Composite body = new Composite(scroll, SWT.NONE);
		GridLayout layout = new GridLayout(1, false);
		layout.marginWidth = 8;
		layout.marginHeight = 6;
		layout.verticalSpacing = 6;
		body.setLayout(layout);
		scroll.setContent(body);
		cardSurface(scroll);
		cardSurface(body);
		bindMinSize(scroll, body);
		return scroll;
	}

	/**
	 * TabItem control: compact FillLayout holder so GTK sizes the inner V+H
	 * {@link ScrolledComposite} to the folder client instead of clipping.
	 */
	public static Composite tabHolder(Composite tabFolder) {

		Composite holder = compact(tabFolder);
		holder.setLayout(new FillLayout());
		return holder;
	}

	/**
	 * GTK TabFolder often sizes the selected control to preferred width
	 * (wide tables) and clips. Pin the selected page to the folder client.
	 */
	public static void constrainToClient(TabFolder tabs) {

		if(tabs == null || tabs.isDisposed()) {
			return;
		}
		Listener resize = e -> layoutSelectedTab(tabs);
		tabs.addListener(SWT.Resize, resize);
		tabs.addListener(SWT.Selection, resize);
		layoutSelectedTab(tabs);
	}

	/**
	 * Same pin as {@link #constrainToClient(TabFolder)} for plant
	 * {@link CTabFolder} pages (wizard and 白酒分析).
	 */
	public static void constrainToClient(CTabFolder tabs) {

		if(tabs == null || tabs.isDisposed()) {
			return;
		}
		Listener resize = e -> layoutSelectedTab(tabs);
		tabs.addListener(SWT.Resize, resize);
		tabs.addListener(SWT.Selection, resize);
		layoutSelectedTab(tabs);
	}

	public static Composite tabBody(Composite tabFolder) {

		return bodyOf(wrapVertical(tabHolder(tabFolder)));
	}

	public static Composite tabControlOf(Composite body) {

		Control scroll = body == null ? null : body.getParent();
		Control holder = scroll == null ? null : scroll.getParent();
		return holder instanceof Composite composite ? composite : body;
	}

	public static Composite bodyOf(ScrolledComposite scroll) {

		Control content = scroll.getContent();
		return content instanceof Composite composite ? composite : scroll;
	}

	public static void bindMinSize(ScrolledComposite scroll, Composite body) {

		if(scroll == null || body == null) {
			return;
		}
		final boolean[] busy = {false};
		Listener update = e -> {
			if(busy[0] || scroll.isDisposed() || body.isDisposed()) {
				return;
			}
			busy[0] = true;
			try {
				int client = scroll.getClientArea().width;
				int wrap = client > 40 ? Math.max(1, client - 24) : SWT.DEFAULT;
				if(wrap != SWT.DEFAULT) {
					reflowWraps(body, wrap);
					body.layout(true, false);
				}
				Point wrapped = body.computeSize(wrap, SWT.DEFAULT);
				scroll.setMinSize(wrapped);
			} finally {
				busy[0] = false;
			}
		};
		scroll.addListener(SWT.Resize, update);
		update.handleEvent(null);
	}

	/**
	 * SWT WRAP labels only reflow when GridData.widthHint matches the client.
	 * Walk the body after sash / tab resize so prose is not clipped.
	 */
	public static void reflowWraps(Control root, int width) {

		if(root == null || root.isDisposed() || width <= 0) {
			return;
		}
		if(root instanceof Label label && (label.getStyle() & SWT.WRAP) != 0) {
			applyWrapWidth(label, width);
			Composite host = label.getParent();
			if(host != null && host.getLayout() instanceof FillLayout) {
				applyWrapWidth(host, width);
			}
		}
		if(root instanceof Composite composite) {
			int inner = width;
			if(composite.getLayout() instanceof GridLayout grid) {
				inner = Math.max(1, width - grid.marginWidth * 2 - grid.marginLeft - grid.marginRight);
			}
			Control[] children = composite.getChildren();
			if(children != null) {
				for(Control child : children) {
					reflowWraps(child, inner);
				}
			}
		}
	}

	private static void applyWrapWidth(Control control, int width) {

		if(control == null || control.isDisposed()) {
			return;
		}
		Object layoutData = control.getLayoutData();
		if(layoutData instanceof GridData data && (data.grabExcessHorizontalSpace || data.horizontalSpan > 1 || data.widthHint == 1 || data.widthHint == SWT.DEFAULT)) {
			data.widthHint = Math.max(1, width - 8);
		}
	}

	/**
	 * Flat section. An SWT {@code Group} draws another window frame inside
	 * the page; the heading and a short accent rule replace that border.
	 */
	public static Composite group(Composite parent, String title, int columns) {

		int span = Math.max(1, columns);
		Composite section = new Composite(parent, SWT.NONE);
		GridLayout layout = new GridLayout(span, false);
		layout.marginWidth = 0;
		layout.marginHeight = 2;
		layout.verticalSpacing = 4;
		section.setLayout(layout);
		section.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));
		cardSurface(section);
		if(title != null && !title.isBlank()) {
			Label heading = new Label(section, SWT.NONE);
			heading.setText(title);
			heading.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, span, 1));
			card(heading);
			Color[] colors = palette(section.getDisplay());
			if(colors != null) {
				heading.setForeground(colors[INK]);
			}
			Composite rule = new Composite(section, SWT.NONE);
			GridData ruleData = new GridData(SWT.FILL, SWT.CENTER, true, false, span, 1);
			ruleData.heightHint = 2;
			rule.setLayoutData(ruleData);
			if(colors != null) {
				rule.setBackground(colors[ACCENT]);
			}
		}
		return section;
	}

	/**
	 * Accent action (保存方法 / 生成报告 / 推荐积分).
	 */
	public static BaijiuPlantButton primary(Composite parent, String text, Listener listener) {

		return push(parent, text, true, listener);
	}

	/**
	 * Quiet flat action. Same click as a push button, without dialog chrome.
	 */
	public static BaijiuPlantButton command(Composite parent, String text, Listener listener) {

		return push(parent, text, false, listener);
	}

	private static BaijiuPlantButton push(Composite parent, String text, boolean primary, Listener listener) {

		BaijiuPlantButton button = new BaijiuPlantButton(parent, primary);
		button.setText(text);
		if(listener != null) {
			button.addListener(SWT.Selection, listener);
		}
		return button;
	}

	public static Composite row(Composite parent, int columns) {

		Composite row = new Composite(parent, SWT.NONE);
		row.setLayout(new GridLayout(columns, false));
		row.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		cardSurface(row);
		return row;
	}

	/**
	 * Push-button strip that wraps to the sash instead of clipping a
	 * multi-column GridLayout row.
	 */
	public static Composite buttonRow(Composite parent) {

		Composite row = new Composite(parent, SWT.NONE);
		RowLayout layout = new RowLayout(SWT.HORIZONTAL);
		layout.wrap = true;
		layout.pack = true;
		layout.justify = false;
		layout.spacing = 6;
		layout.marginWidth = 0;
		layout.marginHeight = 0;
		layout.marginTop = 0;
		layout.marginBottom = 0;
		layout.marginLeft = 0;
		layout.marginRight = 0;
		row.setLayout(layout);
		GridData data = new GridData(SWT.FILL, SWT.CENTER, true, false);
		data.widthHint = 1;
		row.setLayoutData(data);
		cardSurface(row);
		return row;
	}

	/**
	 * Task page: scrolling form and tables on the left, a fixed action column
	 * on the right. Buttons live beside the content, so they do not add a
	 * stacked row above the 谱图/采集 sash.
	 */
	public static WorkbenchPage railBody(Composite parent) {

		if(parent == null || parent.isDisposed()) {
			return null;
		}
		fillClient(parent);
		Composite split = new Composite(parent, SWT.NONE);
		layoutSplit(split);
		cardSurface(split);
		return finishRail(split, parent);
	}

	/**
	 * Same split as {@link #railBody(Composite)} for one 白酒分析 tab. The
	 * returned {@link WorkbenchPage#chrome()} is the tab control.
	 */
	public static WorkbenchPage railTab(Composite tabFolder) {

		Composite holder = tabHolder(tabFolder);
		Composite split = new Composite(holder, SWT.NONE);
		layoutSplit(split);
		cardSurface(split);
		return finishRail(split, holder);
	}

	/**
	 * Stretch one rail action to the column width so Chinese labels stay on
	 * one line and the buttons line up.
	 */
	public static void inRail(Control control) {

		if(control == null || control.isDisposed()) {
			return;
		}
		GridData data = new GridData(SWT.FILL, SWT.CENTER, true, false);
		data.widthHint = RAIL - 16;
		control.setLayoutData(data);
	}

	/** Quiet spacer between groups of rail actions. Not a second title. */
	public static void railGap(Composite rail) {

		if(rail == null || rail.isDisposed()) {
			return;
		}
		Composite gap = new Composite(rail, SWT.NONE);
		GridData data = new GridData(SWT.FILL, SWT.CENTER, true, false);
		data.heightHint = 8;
		gap.setLayoutData(data);
		cardSurface(gap);
	}

	public static BaijiuPlantButton railPrimary(Composite rail, String text, Listener listener) {

		BaijiuPlantButton button = primary(rail, text, listener);
		inRail(button);
		return button;
	}

	public static BaijiuPlantButton railCommand(Composite rail, String text, Listener listener) {

		BaijiuPlantButton button = command(rail, text, listener);
		inRail(button);
		return button;
	}

	/**
	 * Ask the enclosing {@link ScrolledComposite} to recompute its min size
	 * after a wrap label changes.
	 */
	public static void reflow(Control control) {

		Control node = control;
		while(node != null && !node.isDisposed()) {
			if(node instanceof ScrolledComposite scroll) {
				scroll.notifyListeners(SWT.Resize, new Event());
				return;
			}
			node = node.getParent();
		}
	}

	/**
	 * GTK {@code Text}/{@code Combo} ignore {@code widthHint} when the cell is
	 * wider than the hint. Nest the control in a FillLayout host whose
	 * GridData is the real cap.
	 */
	public static Composite widthHost(Composite parent, int widthHint) {

		Composite host = new Composite(parent, SWT.NONE);
		host.setLayout(new FillLayout());
		host.setLayoutData(fixed(widthHint));
		return host;
	}

	public static Label hint(Composite parent, String text) {

		return hint(parent, text, 1);
	}

	/**
	 * GTK {@code Label} WRAP only reflows when the control is given a real
	 * width (FillLayout host + {@code widthHint}). Direct GridData on the
	 * Label still clips the right edge of plant chrome.
	 */
	public static Label hint(Composite parent, String text, int horizontalSpan) {

		Composite host = new Composite(parent, SWT.NONE);
		host.setLayout(new FillLayout());
		GridData data = wrapHint();
		data.horizontalSpan = Math.max(1, horizontalSpan);
		host.setLayoutData(data);
		cardSurface(host);
		Label label = new Label(host, SWT.WRAP);
		label.setText(text == null ? "" : text);
		card(label);
		return label;
	}

	public static Text labeledText(Composite parent, String title, int widthHint) {

		label(parent, title);
		Text text = new Text(widthHost(parent, widthHint), SWT.BORDER);
		text.addModifyListener(event -> text.setToolTipText(text.getText()));
		return text;
	}

	public static Text labeledFill(Composite parent, String title, int widthHint) {

		return labeledText(parent, title, widthHint);
	}

	public static Text labeledWrap(Composite parent, String title, int horizontalSpan, int heightHint) {

		label(parent, title);
		Composite host = new Composite(parent, SWT.NONE);
		host.setLayout(new FillLayout());
		GridData data = new GridData(SWT.LEFT, SWT.FILL, false, false, Math.max(1, horizontalSpan), 1);
		data.widthHint = NOTES;
		data.heightHint = heightHint > 0 ? heightHint : 48;
		host.setLayoutData(data);
		return new Text(host, SWT.BORDER | SWT.MULTI | SWT.WRAP | SWT.V_SCROLL);
	}

	public static Text labeledRemarks(Composite parent, String title, int horizontalSpan) {

		label(parent, title);
		Composite host = new Composite(parent, SWT.NONE);
		host.setLayout(new FillLayout());
		GridData data = remarks();
		data.horizontalSpan = Math.max(1, horizontalSpan);
		host.setLayoutData(data);
		return new Text(host, SWT.BORDER | SWT.MULTI | SWT.WRAP | SWT.V_SCROLL);
	}

	public static Combo labeledCombo(Composite parent, String title, String[] items, int widthHint) {

		label(parent, title);
		Combo combo = new Combo(widthHost(parent, widthHint), SWT.DROP_DOWN | SWT.READ_ONLY);
		if(items != null) {
			combo.setItems(items);
			if(items.length > 0) {
				combo.select(0);
			}
		}
		return combo;
	}

	/**
	 * A table that fills the main column. Unlike {@link #table(Composite, int)}
	 * it does not shrink to the column sum, so the calibration page does not
	 * leave a blank band between the grid and the action rail.
	 */
	public static Table fillingTable(Composite parent, int heightHint) {

		Composite host = new Composite(parent, SWT.NONE);
		host.setLayout(new FillLayout());
		GridData data = new GridData(SWT.FILL, SWT.FILL, true, true);
		data.heightHint = heightHint > 0 ? heightHint : 160;
		data.minimumHeight = 72;
		host.setLayoutData(data);
		cardSurface(host);
		Table table = new Table(host, SWT.BORDER | SWT.FULL_SELECTION | SWT.V_SCROLL | SWT.H_SCROLL);
		table.setHeaderVisible(true);
		table.setLinesVisible(true);
		table.addListener(SWT.Resize, event -> stretchLastColumn(table));
		return table;
	}

	private static void stretchLastColumn(Table table) {

		if(table == null || table.isDisposed() || table.getColumnCount() == 0 || Boolean.TRUE.equals(table.getData("baijiu.stretching"))) {
			return;
		}
		table.setData("baijiu.stretching", Boolean.TRUE);
		try {
			TableColumn[] columns = table.getColumns();
			int used = table.getBorderWidth() * 2;
			for(int i = 0; i < columns.length - 1; i++) {
				used += columns[i].getWidth();
			}
			int extra = table.getClientArea().width - used;
			if(extra > 48) {
				columns[columns.length - 1].setWidth(extra);
			}
		} finally {
			table.setData("baijiu.stretching", Boolean.FALSE);
		}
	}

	public static Table table(Composite parent, int heightHint) {

		Composite host = compact(parent);
		host.setLayout(new FillLayout());
		host.setLayoutData(tableBand(heightHint));
		Table table = new Table(host, SWT.BORDER | SWT.FULL_SELECTION | SWT.V_SCROLL | SWT.H_SCROLL);
		table.setHeaderVisible(true);
		table.setLinesVisible(true);
		return table;
	}

	public static TableColumn column(Table table, String title, int width) {

		TableColumn column = new TableColumn(table, SWT.NONE);
		String label = title == null ? "" : title;
		column.setText(label);
		int capped = Math.min(Math.max(36, width), COLUMN_MAX);
		column.setWidth(capped);
		column.setData(EXPLICIT_WIDTH, Integer.valueOf(capped));
		column.setToolTipText(label);
		return column;
	}

	public static void packLeading(Table table, int count) {

		if(table == null || table.isDisposed()) {
			return;
		}
		TableColumn[] columns = table.getColumns();
		int limit = Math.min(count, columns.length);
		for(int i = 0; i < limit; i++) {
			columns[i].pack();
			if(columns[i].getWidth() < 48) {
				columns[i].setWidth(48);
			}
		}
	}

	/**
	 * Size the table widget to its real columns. {@link #COLUMN_MAX} applies
	 * only when {@link #column(Table, String, int)} first creates a column.
	 * A later drag is stored and kept across window resizes. No placeholder
	 * column is added. When the page is narrower than the columns, the table
	 * uses that width and its own horizontal scrollbar.
	 */
	public static void fillTrailingColumn(Table table) {

		if(table == null || table.isDisposed() || table.getColumnCount() <= 0) {
			return;
		}
		fillTrailingColumn(table, table.getColumnCount() - 1);
	}

	public static void fillTrailingColumn(Table table, int columnIndex) {

		if(table == null || table.isDisposed() || columnIndex < 0 || columnIndex >= table.getColumnCount()) {
			return;
		}
		Listener previous = (Listener)table.getData(FLEX_KEY);
		if(previous != null) {
			table.removeListener(SWT.Resize, previous);
			table.removeListener(SWT.MouseUp, previous);
			table.setData(FLEX_KEY, null);
		}
		for(TableColumn column : table.getColumns()) {
			if(column.getData(EXPLICIT_WIDTH) == null) {
				column.setData(EXPLICIT_WIDTH, Integer.valueOf(Math.max(36, column.getWidth())));
			}
			if(column.getToolTipText() == null || column.getToolTipText().isBlank()) {
				column.setToolTipText(column.getText());
			}
			hookColumnDrag(table, column);
		}
		installCellTip(table);
		Listener fit = event -> {
			if(event.type == SWT.MouseUp && event.y > table.getHeaderHeight()) {
				return;
			}
			if(event.type == SWT.MouseUp) {
				rememberDraggedWidths(table);
			}
			fitColumns(table);
		};
		table.setData(FLEX_KEY, fit);
		table.addListener(SWT.Resize, fit);
		table.addListener(SWT.MouseUp, fit);
		table.addListener(SWT.Dispose, event -> {
			table.removeListener(SWT.Resize, fit);
			table.removeListener(SWT.MouseUp, fit);
		});
		fitColumns(table);
	}

	/**
	 * Measure header and current cells into the column widths, then stop the
	 * table widget at that sum. A column the user has dragged is left alone.
	 * An empty table keeps the width it was created with.
	 */
	public static void fitColumns(Table table) {

		if(table == null || table.isDisposed() || Boolean.TRUE.equals(table.getData(FITTING))) {
			return;
		}
		int generation = table.getItemCount();
		Object seen = table.getData(CONTENT_GEN);
		if(!(seen instanceof Integer value) || value.intValue() != generation) {
			table.setData(CONTENT_GEN, Integer.valueOf(generation));
			applyContentWidths(table);
		}
		fitTableWidget(table);
	}

	private static void hookColumnDrag(Table table, TableColumn column) {

		if(column.getData("baijiu.hooked") instanceof Listener) {
			return;
		}
		Listener drag = event -> {
			if(Boolean.TRUE.equals(table.getData(FITTING)) || column.isDisposed()) {
				return;
			}
			if((event.stateMask & SWT.BUTTON1) == 0) {
				return;
			}
			column.setData(EXPLICIT_WIDTH, Integer.valueOf(Math.max(36, column.getWidth())));
			column.setData(USER_SIZED, Boolean.TRUE);
			fitTableWidget(table);
		};
		column.setData("baijiu.hooked", drag);
		column.addListener(SWT.Resize, drag);
		column.addListener(SWT.Dispose, event -> column.removeListener(SWT.Resize, drag));
	}

	private static void rememberDraggedWidths(Table table) {

		TableColumn[] columns = table.getColumns();
		boolean capped = lastColumnIsFilling(table, columns);
		for(int i = 0; i < columns.length; i++) {
			int width = columns[i].getWidth();
			int known = explicitWidth(columns[i], width);
			if(capped && i == columns.length - 1 && width > known + 8) {
				continue;
			}
			if(width >= 36 && Math.abs(width - known) > 2) {
				columns[i].setData(EXPLICIT_WIDTH, Integer.valueOf(width));
				columns[i].setData(USER_SIZED, Boolean.TRUE);
			}
		}
	}

	private static boolean lastColumnIsFilling(Table table, TableColumn[] columns) {

		int explicitSum = 0;
		for(TableColumn column : columns) {
			explicitSum += explicitWidth(column, column.getWidth());
		}
		Control sized = table;
		Composite page = table.getParent();
		if(page != null && page.getLayout() instanceof FillLayout && page.getLayoutData() instanceof GridData) {
			sized = page;
			page = page.getParent();
		}
		int available = page == null || page.isDisposed() ? Integer.MAX_VALUE : page.getClientArea().width;
		return available < explicitSum && sized.getSize().x <= available + 4;
	}

	private static int explicitWidth(TableColumn column, int fallback) {

		Object explicit = column.getData(EXPLICIT_WIDTH);
		return explicit instanceof Integer value ? value.intValue() : fallback;
	}

	private static void applyContentWidths(Table table) {

		if(table.getItemCount() == 0 || Boolean.TRUE.equals(table.getData(FITTING))) {
			return;
		}
		table.setData(FITTING, Boolean.TRUE);
		GC gc = new GC(table);
		try {
			TableColumn[] columns = table.getColumns();
			TableItem[] items = table.getItems();
			int sample = Math.min(items.length, 40);
			for(int i = 0; i < columns.length; i++) {
				TableColumn column = columns[i];
				if(Boolean.TRUE.equals(column.getData(USER_SIZED))) {
					continue;
				}
				String header = column.getText() == null ? "" : column.getText();
				int width = gc.stringExtent(header).x + 28;
				for(int row = 0; row < sample; row++) {
					String cell = items[row].getText(i);
					if(cell != null && !cell.isEmpty()) {
						width = Math.max(width, gc.stringExtent(cell).x + 18);
					}
				}
				width = Math.min(Math.max(width, 36), contentCap(header));
				if(explicitWidth(column, -1) != width) {
					column.setData(EXPLICIT_WIDTH, Integer.valueOf(width));
					column.setWidth(width);
				}
			}
		} finally {
			gc.dispose();
			table.setData(FITTING, Boolean.FALSE);
		}
	}

	private static int contentCap(String header) {

		if(header.contains("备注") || header.contains("说明") || header.contains("谱图") || header.contains("路径") || header.contains("来源")) {
			return NOTES;
		}
		if(header.contains("方法")) {
			return METHOD_MAX;
		}
		return COLUMN_MAX;
	}

	private static void fitTableWidget(Table table) {

		if(table == null || table.isDisposed() || Boolean.TRUE.equals(table.getData(FITTING))) {
			return;
		}
		table.setData(FITTING, Boolean.TRUE);
		try {
			int columnsWidth = 0;
			int count = 0;
			for(TableColumn column : table.getColumns()) {
				count++;
				Object explicit = column.getData(EXPLICIT_WIDTH);
				int width = explicit instanceof Integer value ? value.intValue() : column.getWidth();
				columnsWidth += Math.max(width, 1);
			}
			if(count == 0) {
				return;
			}
			int chrome = table.computeTrim(0, 0, columnsWidth, table.getHeaderHeight() + 8).width - columnsWidth;
			if(chrome < 6) {
				chrome = 6;
			}
			int wanted = columnsWidth + chrome;
			Control sized = table;
			Composite page = table.getParent();
			if(page != null && page.getLayout() instanceof org.eclipse.swt.layout.FillLayout && page.getLayoutData() instanceof GridData) {
				sized = page;
				page = page.getParent();
			}
			int available = page == null || page.isDisposed() ? wanted : page.getClientArea().width;
			if(available < 48) {
				available = wanted;
			}
			int target = Math.min(wanted, available);
			if(sized.getLayoutData() instanceof GridData data) {
				boolean changed = data.widthHint != target || data.grabExcessHorizontalSpace || data.horizontalAlignment != SWT.LEFT;
				data.grabExcessHorizontalSpace = false;
				data.horizontalAlignment = SWT.LEFT;
				data.widthHint = target;
				if(changed && page != null && !page.isDisposed()) {
					page.layout(true, true);
				}
			}
		} finally {
			table.setData(FITTING, Boolean.FALSE);
		}
	}

	public static void ensureGrid(Composite parent) {

		if(parent != null && !parent.isDisposed() && !(parent.getLayout() instanceof GridLayout)) {
			parent.setLayout(new GridLayout(1, false));
		}
	}

	private static void label(Composite parent, String title) {

		Label label = new Label(parent, SWT.NONE);
		label.setText(title == null ? "" : title);
		card(label);
	}

	/**
	 * One white card surface so nested composites do not read as gray windows.
	 */
	public static void cardSurface(Composite composite) {

		if(composite == null || composite.isDisposed()) {
			return;
		}
		card(composite);
		composite.setBackgroundMode(SWT.INHERIT_DEFAULT);
	}

	public static void card(Control control) {

		if(control == null || control.isDisposed()) {
			return;
		}
		Color[] colors = palette(control.getDisplay());
		if(colors == null) {
			return;
		}
		control.setBackground(colors[FILL]);
	}

	private static Color[] palette(Display display) {

		if(display == null || display.isDisposed()) {
			return null;
		}
		boolean hook = false;
		synchronized(PALETTE) {
			Color[] existing = PALETTE.get(display);
			if(existing != null) {
				return existing;
			}
			hook = true;
		}
		if(hook) {
			try {
				/*
				 * Register outside the cache lock. disposeExec can run
				 * inline while the display is already closing.
				 */
				display.disposeExec(() -> releasePalette(display));
			} catch(RuntimeException | LinkageError e) {
				// headless
			}
		}
		Color[] created;
		try {
			created = new Color[]{ //
					new Color(display, 255, 255, 255), //
					new Color(display, 36, 72, 97), //
					new Color(display, 31, 111, 168) //
			};
		} catch(RuntimeException | LinkageError e) {
			return null;
		}
		synchronized(PALETTE) {
			Color[] existing = PALETTE.get(display);
			if(existing != null) {
				disposeColors(created);
				return existing;
			}
			PALETTE.put(display, created);
			return created;
		}
	}

	private static void releasePalette(Display display) {

		Color[] colors;
		synchronized(PALETTE) {
			colors = PALETTE.remove(display);
		}
		disposeColors(colors);
	}

	private static void disposeColors(Color[] colors) {

		if(colors == null) {
			return;
		}
		for(Color color : colors) {
			if(color != null && !color.isDisposed()) {
				color.dispose();
			}
		}
	}

	private static Composite compact(Composite parent) {

		return new Composite(parent, SWT.NONE) {

			@Override
			public Point computeSize(int wHint, int hHint, boolean changed) {

				if(wHint == SWT.DEFAULT && hHint == SWT.DEFAULT) {
					return clientPreferred(wHint, hHint);
				}
				return super.computeSize(wHint, hHint, changed);
			}
		};
	}

	private static ScrolledComposite scrolledVertical(Composite parent) {

		ScrolledComposite scroll = new ScrolledComposite(parent, SWT.V_SCROLL) {

			@Override
			public Point computeSize(int wHint, int hHint, boolean changed) {

				if(wHint == SWT.DEFAULT && hHint == SWT.DEFAULT) {
					return new Point(RAIL, 1);
				}
				return super.computeSize(wHint, hHint, changed);
			}
		};
		scroll.setExpandHorizontal(true);
		scroll.setExpandVertical(true);
		scroll.setAlwaysShowScrollBars(false);
		return scroll;
	}

	private static ScrolledComposite scrolled(Composite parent) {

		ScrolledComposite scroll = new ScrolledComposite(parent, SWT.V_SCROLL | SWT.H_SCROLL) {

			@Override
			public Point computeSize(int wHint, int hHint, boolean changed) {

				if(wHint == SWT.DEFAULT && hHint == SWT.DEFAULT) {
					return clientPreferred(wHint, hHint);
				}
				return super.computeSize(wHint, hHint, changed);
			}
		};
		scroll.setExpandHorizontal(true);
		scroll.setExpandVertical(true);
		scroll.setAlwaysShowScrollBars(false);
		return scroll;
	}

	private static void layoutSelectedTab(TabFolder tabs) {

		if(tabs == null || tabs.isDisposed()) {
			return;
		}
		int index = tabs.getSelectionIndex();
		if(index < 0) {
			return;
		}
		TabItem item = tabs.getItem(index);
		Control control = item.getControl();
		if(control == null || control.isDisposed()) {
			return;
		}
		Rectangle client = tabs.getClientArea();
		if(client.width > 0 && client.height > 0) {
			control.setBounds(client);
		}
	}

	private static void layoutSelectedTab(CTabFolder tabs) {

		if(tabs == null || tabs.isDisposed()) {
			return;
		}
		int index = tabs.getSelectionIndex();
		if(index < 0) {
			return;
		}
		CTabItem item = tabs.getItem(index);
		Control control = item.getControl();
		if(control == null || control.isDisposed()) {
			return;
		}
		Rectangle client = tabs.getClientArea();
		if(client.width > 0 && client.height > 0) {
			control.setBounds(client);
		}
	}

	private static void layoutSplit(Composite split) {

		GridLayout layout = new GridLayout(3, false);
		layout.marginWidth = 8;
		layout.marginHeight = 4;
		layout.horizontalSpacing = 8;
		layout.verticalSpacing = 0;
		split.setLayout(layout);
	}

	private static WorkbenchPage finishRail(Composite split, Composite chrome) {

		ScrolledComposite mainScroll = scrolled(split);
		mainScroll.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		Composite main = new Composite(mainScroll, SWT.NONE);
		GridLayout mainLayout = new GridLayout(1, false);
		mainLayout.marginWidth = 0;
		mainLayout.marginHeight = 0;
		mainLayout.verticalSpacing = 4;
		main.setLayout(mainLayout);
		mainScroll.setContent(main);
		cardSurface(mainScroll);
		cardSurface(main);
		bindMinSize(mainScroll, main);

		Composite rule = new Composite(split, SWT.NONE);
		GridData ruleData = new GridData(SWT.CENTER, SWT.FILL, false, true);
		ruleData.widthHint = 2;
		rule.setLayoutData(ruleData);
		Color[] colors = palette(split.getDisplay());
		if(colors != null) {
			rule.setBackground(colors[ACCENT]);
		}

		ScrolledComposite railScroll = scrolledVertical(split);
		railScroll.setLayoutData(railData());
		cardSurface(railScroll);
		Composite rail = new Composite(railScroll, SWT.NONE);
		GridLayout railLayout = new GridLayout(1, false);
		railLayout.marginWidth = 0;
		railLayout.marginHeight = 0;
		railLayout.verticalSpacing = 4;
		rail.setLayout(railLayout);
		railScroll.setContent(rail);
		cardSurface(rail);
		bindRail(railScroll, rail);
		return new WorkbenchPage(main, rail, chrome);
	}

	private static GridData railData() {

		GridData data = new GridData(SWT.FILL, SWT.FILL, false, true);
		data.widthHint = RAIL;
		data.minimumWidth = RAIL;
		return data;
	}

	private static void bindRail(ScrolledComposite scroll, Composite rail) {

		if(scroll == null || rail == null) {
			return;
		}
		final boolean[] busy = {false};
		Listener update = e -> {
			if(busy[0] || scroll.isDisposed() || rail.isDisposed()) {
				return;
			}
			busy[0] = true;
			try {
				int client = scroll.getClientArea().width;
				int width = client > 20 ? client : RAIL;
				Point size = rail.computeSize(width, SWT.DEFAULT, true);
				scroll.setMinSize(Math.max(RAIL, size.x), size.y);
			} finally {
				busy[0] = false;
			}
		};
		scroll.addListener(SWT.Resize, update);
		update.handleEvent(null);
	}

	private static void installCellTip(Table table) {

		if(Boolean.TRUE.equals(table.getData("baijiu.tip"))) {
			return;
		}
		table.setData("baijiu.tip", Boolean.TRUE);
		Listener hover = event -> {
			if(table.isDisposed()) {
				return;
			}
			TableItem item = table.getItem(new Point(event.x, event.y));
			if(item == null) {
				table.setToolTipText(null);
				return;
			}
			int index = columnIndexAt(table, event.x);
			String text = index >= 0 && index < table.getColumnCount() ? item.getText(index) : "";
			table.setToolTipText(text == null || text.isBlank() ? null : text);
		};
		table.addListener(SWT.MouseHover, hover);
		table.addListener(SWT.Dispose, event -> table.removeListener(SWT.MouseHover, hover));
	}

	private static int columnIndexAt(Table table, int x) {

		int cursor = 0;
		TableColumn[] columns = table.getColumns();
		for(int i = 0; i < columns.length; i++) {
			cursor += columns[i].getWidth();
			if(x < cursor) {
				return i;
			}
		}
		return columns.length - 1;
	}

	/**
	 * Left main column plus the right action rail for one task page.
	 */
	public static final class WorkbenchPage {

		private final Composite main;
		private final Composite rail;
		private final Composite chrome;

		private WorkbenchPage(Composite main, Composite rail, Composite chrome) {

			this.main = main;
			this.rail = rail;
			this.chrome = chrome;
		}

		public Composite main() {

			return main;
		}

		public Composite rail() {

			return rail;
		}

		/** Tab control, or the filled host when the page is not inside a tab. */
		public Composite chrome() {

			return chrome;
		}
	}

	/**
	 * Fills the parent client on layout; reports a 1×1 preferred size so a
	 * GTK TabFolder / sash does not grow to the form's table width and clip.
	 */
	private static final class ClientFillLayout extends Layout {

		@Override
		protected Point computeSize(Composite composite, int wHint, int hHint, boolean flushCache) {

			return clientPreferred(wHint, hHint);
		}

		@Override
		protected void layout(Composite composite, boolean flushCache) {

			Rectangle client = composite.getClientArea();
			Control[] children = composite.getChildren();
			if(children == null) {
				return;
			}
			for(Control child : children) {
				if(child != null && !child.isDisposed()) {
					child.setBounds(client);
				}
			}
		}
	}
}
