package com.touchgrass.app.ui;

import android.view.View;
import android.widget.TextView;

import com.touchgrass.app.R;

/**
 * Drives the shared view_state include: loading spinner, or a message with an optional
 * action (retry / explore), shown in place of the screen's content.
 */
public final class StateView {

    private final View root;
    private final View content;
    private final View progress;
    private final View messageGroup;
    private final TextView message;
    private final TextView action;
    private final int hiddenContentVisibility;

    /** Overlay mode: the state covers the content, which keeps its space (INVISIBLE). */
    public StateView(View stateRoot, View content) {
        this(stateRoot, content, false);
    }

    /**
     * @param stateRoot the included view_state root
     * @param content the view it replaces
     * @param collapseContent true when the state sits below the content in a list (content GONE)
     */
    public StateView(View stateRoot, View content, boolean collapseContent) {
        this.hiddenContentVisibility = collapseContent ? View.GONE : View.INVISIBLE;
        this.root = stateRoot;
        this.content = content;
        this.progress = stateRoot.findViewById(R.id.state_progress);
        this.messageGroup = stateRoot.findViewById(R.id.state_message_group);
        this.message = stateRoot.findViewById(R.id.state_message);
        this.action = stateRoot.findViewById(R.id.state_action);
    }

    public void showLoading() {
        root.setVisibility(View.VISIBLE);
        progress.setVisibility(View.VISIBLE);
        messageGroup.setVisibility(View.GONE);
        content.setVisibility(hiddenContentVisibility);
    }

    public void showContent() {
        root.setVisibility(View.GONE);
        content.setVisibility(View.VISIBLE);
    }

    public void showError(String text, Runnable retry) {
        showMessage(text, root.getContext().getString(R.string.try_again), retry);
    }

    public void showEmpty(String text) {
        showMessage(text, null, null);
    }

    public void showMessage(String text, String actionLabel, Runnable onAction) {
        root.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);
        messageGroup.setVisibility(View.VISIBLE);
        content.setVisibility(hiddenContentVisibility);
        message.setText(text);
        if (actionLabel != null && onAction != null) {
            action.setVisibility(View.VISIBLE);
            action.setText(actionLabel);
            action.setOnClickListener(v -> onAction.run());
        } else {
            action.setVisibility(View.GONE);
            action.setOnClickListener(null);
        }
    }
}
