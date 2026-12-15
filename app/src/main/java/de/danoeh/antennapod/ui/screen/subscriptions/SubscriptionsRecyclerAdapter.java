package de.danoeh.antennapod.ui.screen.subscriptions;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.activity.MainActivity;
import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.storage.preferences.UserPreferences;
import de.danoeh.antennapod.ui.SelectableAdapter;
import de.danoeh.antennapod.ui.common.ThemeUtils;
import de.danoeh.antennapod.ui.screen.feed.FeedItemlistFragment;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter for subscriptions
 */
public class SubscriptionsRecyclerAdapter extends SelectableAdapter<SubscriptionViewHolder> {
    private final WeakReference<MainActivity> mainActivityRef;
    private List<Feed> listItems;
    private Map<Long, Integer> feedCounters;
    private Map<Integer, String> headers = new HashMap<>();
    private Map<Integer, Integer> headerCounts = new HashMap<>();
    private static final int[] CATEGORY_COLORS = {
        0xFF1E88E5, 0xFFE53935, 0xFF43A047, 0xFFFB8C00,
        0xFF8E24AA, 0xFF00897B, 0xFFD81B60, 0xFF5E35B1
    };
    private int columnCount = 3;

    public SubscriptionsRecyclerAdapter(MainActivity mainActivity) {
        super(mainActivity);
        this.mainActivityRef = new WeakReference<>(mainActivity);
        this.listItems = new ArrayList<>();
        this.feedCounters = Map.of();
        setHasStableIds(true);
    }

    public void setColumnCount(int columnCount) {
        this.columnCount = columnCount;
    }

    public Object getItem(int position) {
        return listItems.get(position);
    }

    @NonNull
    @Override
    public SubscriptionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == R.id.view_type_subscription_category_header) {
            View itemView = LayoutInflater.from(mainActivityRef.get())
                    .inflate(R.layout.subscription_category_header, parent, false);
            return new SubscriptionViewHolder(itemView, mainActivityRef.get());
        }
        if (viewType == R.id.view_type_subscription_list) {
            View itemView = LayoutInflater.from(mainActivityRef.get())
                    .inflate(R.layout.subscription_list_item, parent, false);
            return new SubscriptionViewHolder(itemView, mainActivityRef.get());
        }
        View itemView = LayoutInflater.from(mainActivityRef.get())
                .inflate(R.layout.subscription_grid_item, parent, false);
        itemView.findViewById(R.id.titleLabel).setVisibility(
                viewType == R.id.view_type_subscription_grid_with_title ? View.VISIBLE : View.GONE);
        return new SubscriptionViewHolder(itemView, mainActivityRef.get());
    }

    @Override
    public void onBindViewHolder(@NonNull SubscriptionViewHolder holder, int position) {
        if (isHeader(position)) {
            int index = 0;
            for (int headerPosition : headers.keySet()) {
                if (headerPosition < position) {
                    index++;
                }
            }
            int color = CATEGORY_COLORS[index % CATEGORY_COLORS.length];
            float radius = 6 * holder.itemView.getResources().getDisplayMetrics().density;
            GradientDrawable band = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[] {(color & 0x00FFFFFF) | 0x38000000, (color & 0x00FFFFFF) | 0x10000000, 0});
            band.setCornerRadius(radius);
            holder.itemView.findViewById(R.id.categoryBand).setBackground(band);
            GradientDrawable accent = new GradientDrawable();
            accent.setColor(color);
            accent.setCornerRadius(radius);
            holder.itemView.findViewById(R.id.categoryAccent).setBackground(accent);
            GradientDrawable line = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[] {color, (color & 0x00FFFFFF) | 0x20000000});
            line.setCornerRadius(radius);
            holder.itemView.findViewById(R.id.categoryLine).setBackground(line);
            GradientDrawable pill = new GradientDrawable();
            pill.setColor((color & 0x00FFFFFF) | 0x40000000);
            pill.setStroke(Math.round(radius / 6), color);
            pill.setCornerRadius(radius * 3);
            TextView count = holder.itemView.findViewById(R.id.categoryCount);
            count.setBackground(pill);
            count.setText(String.valueOf(headerCounts.containsKey(position) ? headerCounts.get(position) : 0));
            ((TextView) holder.itemView.findViewById(R.id.categoryTitle)).setText(headers.get(position));
            return;
        }
        Feed feed = listItems.get(position);
        holder.bind(feed, columnCount, feedCounters.containsKey(feed.getId()) ? feedCounters.get(feed.getId()) : 0);
        int cardMargin = 0;
        if (inActionMode()) {
            if (holder.selectIcon != null) {
                holder.selectIcon.setVisibility(View.VISIBLE);
                holder.gradient.setVisibility(View.VISIBLE);
                holder.itemView.setSelected(isSelected(position));
                holder.selectIcon.setImageResource(isSelected(position)
                        ? R.drawable.circle_checked : R.drawable.circle_unchecked);
                cardMargin = isSelected(position) ? (int) convertDpToPixel(
                        holder.itemView.getContext(), 12f) : 0;
                holder.count.setVisibility(View.GONE);
            } else {
                holder.itemView.setSelected(isSelected(position));
                holder.itemView.setBackgroundResource(android.R.color.transparent);
                if (isSelected(position)) {
                    holder.itemView.setBackgroundColor(0x88000000
                            + (0xffffff & ThemeUtils.getColorFromAttr(mainActivityRef.get(), R.attr.colorAccent)));
                }
            }
        } else {
            holder.itemView.setSelected(false);
            holder.itemView.setBackgroundResource(android.R.color.transparent);
            if (holder.selectIcon != null) {
                holder.selectIcon.setVisibility(View.GONE);
                holder.gradient.setVisibility(View.GONE);
            }
        }
        animateCardMargin(holder, cardMargin);

        holder.itemView.setOnLongClickListener(v -> {
            if (!inActionMode()) {
                startSelectMode(holder.getBindingAdapterPosition());
                return true;
            }
            return false;
        });
        holder.itemView.setOnClickListener(v -> {
            if (inActionMode()) {
                toggleSelection(holder.getBindingAdapterPosition());
            } else {
                Fragment fragment = FeedItemlistFragment.newInstance(feed.getId());
                mainActivityRef.get().loadChildFragment(fragment);
            }
        });
    }

    public boolean isHeader(int position) {
        return headers.containsKey(position);
    }

    @Override
    public void setSelected(int pos, boolean selected) {
        if (!isHeader(pos)) {
            super.setSelected(pos, selected);
        }
    }

    @Override
    protected void toggleSelection(int pos) {
        setSelected(pos, !isSelected(pos));
        notifyItemChanged(pos, Boolean.TRUE);
        if (getSelectedCount() == 0) {
            endSelectMode();
        }
    }

    @Override
    public void onBindViewHolder(@NonNull SubscriptionViewHolder holder, int position,
                                 @NonNull List<Object> payloads) {
        if (payloads.isEmpty() || holder.selectIcon == null) {
            super.onBindViewHolder(holder, position, payloads);
            return;
        }
        holder.itemView.setSelected(isSelected(position));
        holder.selectIcon.setImageResource(isSelected(position)
                ? R.drawable.circle_checked : R.drawable.circle_unchecked);
        int targetMargin = isSelected(position)
                ? (int) convertDpToPixel(holder.itemView.getContext(), 12f) : 0;
        animateCardMargin(holder, targetMargin);
    }

    private void animateCardMargin(@NonNull SubscriptionViewHolder holder, int targetMargin) {
        if (holder.selectIcon == null) {
            return;
        }
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) holder.card.getLayoutParams();
        int startMargin = params.leftMargin;
        if (startMargin == targetMargin) {
            return;
        }
        ValueAnimator animator = ValueAnimator.ofInt(startMargin, targetMargin);
        animator.setDuration(100);
        animator.addUpdateListener(a -> {
            int margin = (int) a.getAnimatedValue();
            params.leftMargin = margin;
            params.topMargin = margin;
            params.rightMargin = margin;
            params.bottomMargin = margin;
            holder.card.setLayoutParams(params);
        });
        animator.start();
    }

    @Override
    public int getItemCount() {
        return listItems.size();
    }

    @Override
    public long getItemId(int position) {
        if (position >= listItems.size()) {
            return RecyclerView.NO_ID; // Dummy views
        }
        if (isHeader(position)) {
            return -1 - position;
        }
        return listItems.get(position).getId();
    }

    public List<Feed> getSelectedItems() {
        List<Feed> items = new ArrayList<>();
        for (int i = 0; i < getItemCount(); i++) {
            if (isSelected(i) && !isHeader(i)) {
                items.add(listItems.get(i));
            }
        }
        return items;
    }

    public void setItems(List<Feed> listItems, Map<Long, Integer> feedCounters) {
        this.listItems = listItems;
        this.feedCounters = feedCounters;
        this.headers = new HashMap<>();
        this.headerCounts = new HashMap<>();
        notifyDataSetChanged();
    }

    public void setItemsByCategory(List<Feed> feeds, Map<Long, Integer> feedCounters, String noCategory) {
        List<Feed> rows = new ArrayList<>();
        Map<Integer, String> categoryHeaders = new HashMap<>();
        Map<Integer, Integer> categoryCounts = new HashMap<>();
        String lastCategory = null;
        int lastHeader = 0;
        for (Feed feed : feeds) {
            String category = UserPreferences.getFeedCategory(feed.getId());
            if (category.isEmpty()) {
                category = noCategory;
            }
            if (!category.equals(lastCategory)) {
                lastHeader = rows.size();
                categoryHeaders.put(lastHeader, category);
                rows.add(null);
                lastCategory = category;
            }
            categoryCounts.put(lastHeader, categoryCounts.containsKey(lastHeader)
                    ? categoryCounts.get(lastHeader) + 1 : 1);
            rows.add(feed);
        }
        this.listItems = rows;
        this.feedCounters = feedCounters;
        this.headers = categoryHeaders;
        this.headerCounts = categoryCounts;
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        if (isHeader(position)) {
            return R.id.view_type_subscription_category_header;
        } else if (columnCount == 1) {
            return R.id.view_type_subscription_list;
        } else if (UserPreferences.shouldShowSubscriptionTitle()) {
            return R.id.view_type_subscription_grid_with_title;
        } else {
            return R.id.view_type_subscription_grid_without_title;
        }
    }

    public static float convertDpToPixel(Context context, float dp) {
        return dp * context.getResources().getDisplayMetrics().density;
    }

    public static class GridDividerItemDecorator extends RecyclerView.ItemDecoration {
        @Override
        public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
            super.onDraw(c, parent, state);
        }

        @Override
        public void getItemOffsets(@NonNull Rect outRect,
                                   @NonNull View view,
                                   @NonNull RecyclerView parent,
                                   @NonNull RecyclerView.State state) {
            super.getItemOffsets(outRect, view, parent, state);
            Context context = parent.getContext();
            int insetOffset = (int) convertDpToPixel(context, 1f);
            outRect.set(insetOffset, insetOffset, insetOffset, insetOffset);
        }
    }
}
