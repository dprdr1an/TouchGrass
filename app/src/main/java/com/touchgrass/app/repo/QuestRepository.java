package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.data.FilterState;
import com.touchgrass.app.model.CheckInResult;
import com.touchgrass.app.model.MyQuestsPage;
import com.touchgrass.app.model.Page;
import com.touchgrass.app.model.Quest;
import com.touchgrass.app.model.QuestDetail;
import com.touchgrass.app.model.UserQuest;

/** Quest catalog and the user's quest lifecycle. Blocking: call from a background task. */
public interface QuestRepository {

    /** Server-side search with the Explore/Filters selections. */
    Page<Quest> search(FilterState filters, String query, int pageSize) throws ApiException;

    /** Home "Recommended": curated quests the user doesn't already hold. */
    Page<Quest> recommended(int pageSize) throws ApiException;

    QuestDetail detail(String questId) throws ApiException;

    /** status: UserQuest.ACTIVE / COMPLETED / EXPIRED */
    MyQuestsPage myQuests(String status, int pageSize) throws ApiException;

    UserQuest accept(String questId) throws ApiException;

    CheckInResult checkIn(String userQuestId) throws ApiException;
}
