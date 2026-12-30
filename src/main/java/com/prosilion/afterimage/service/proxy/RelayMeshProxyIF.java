package com.prosilion.afterimage.service.proxy;

import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.filter.Filters;
import java.util.Set;
import lombok.NonNull;

public interface RelayMeshProxyIF {
  void activateRequestFlux(@NonNull Filters filters, @NonNull Set<Relay> relays);
  void activateRequestFlux(@NonNull Filters filters, @NonNull Relay relay);
  void dispose();
}
