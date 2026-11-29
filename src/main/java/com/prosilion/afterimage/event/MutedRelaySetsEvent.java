package com.prosilion.afterimage.event;

import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.tag.BaseTag;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.Identity;
import lombok.NonNull;

import java.util.List;

public class MutedRelaySetsEvent extends AbstractMutedRelayEvent {
  public static final String DEFAULT_CONTENT = "MutedRelaySetsEvent";

  public MutedRelaySetsEvent(@NonNull Identity identity, @NonNull RelaysTag relaysTags) throws NostrException {
    this(identity, relaysTags, List.of(), DEFAULT_CONTENT);
  }

  public MutedRelaySetsEvent(@NonNull Identity identity, @NonNull RelaysTag relaysTags, @NonNull String content) throws NostrException {
    this(identity, relaysTags, List.of(), content);
  }

  public MutedRelaySetsEvent(@NonNull Identity identity, @NonNull RelaysTag relaysTags, @NonNull List<BaseTag> baseTags, @NonNull String content) throws NostrException {
    super(identity, relaysTags, Kind.SEARCH_RELAYS_LIST, baseTags, content);
  }

  public MutedRelaySetsEvent(@NonNull GenericEventRecord genericEventRecord) {
    super(genericEventRecord);
  }
}
