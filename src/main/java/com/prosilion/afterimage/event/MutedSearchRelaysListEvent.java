package com.prosilion.afterimage.event;

import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.tag.BaseTag;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.Identity;
import lombok.NonNull;

import java.util.List;

public class MutedSearchRelaysListEvent extends AbstractMutedRelayEvent {
  public static final String DEFAULT_CONTENT = "MutedSearchRelaysEvent";

  public MutedSearchRelaysListEvent(@NonNull Identity identity, @NonNull RelaysTag relaysTags) throws NostrException {
    this(identity, relaysTags, List.of(), DEFAULT_CONTENT);
  }

  public MutedSearchRelaysListEvent(@NonNull Identity identity, @NonNull RelaysTag relaysTags, @NonNull String content) throws NostrException {
    this(identity, relaysTags, List.of(), content);
  }

  public MutedSearchRelaysListEvent(@NonNull Identity identity, @NonNull RelaysTag relaysTags, @NonNull List<BaseTag> baseTags, @NonNull String content) throws NostrException {
    super(identity, relaysTags, Kind.SEARCH_RELAYS_LIST, baseTags, content);
  }

  public MutedSearchRelaysListEvent(@NonNull GenericEventRecord genericEventRecord) {
    super(genericEventRecord);
  }
}
