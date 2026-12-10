package com.prosilion.afterimage.event;

import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BlockedRelaysListEvent;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.tag.BaseTag;
import com.prosilion.nostr.tag.KindTag;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.Identity;
import lombok.NonNull;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

abstract public class AbstractMutedRelayEvent extends BlockedRelaysListEvent {
  public AbstractMutedRelayEvent(
     @NonNull Identity identity,
     @NonNull RelaysTag relaysTags,
     @NonNull Kind kindTag,
     @NonNull List<BaseTag> baseTags,
     @NonNull String content) throws NostrException {
    super(
       identity,
       relaysTags,
       Stream.concat(
             Stream.of(new KindTag(kindTag)),
             baseTags.stream()
                .filter(Predicate.not(KindTag.class::isInstance)))
          .toList(),
       content);
  }

  AbstractMutedRelayEvent(@NonNull GenericEventRecord genericEventRecord) {
    super(genericEventRecord);
  }
}
