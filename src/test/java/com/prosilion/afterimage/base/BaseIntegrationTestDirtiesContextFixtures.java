package com.prosilion.afterimage.base;

import com.prosilion.afterimage.service.BaseTestFixtures;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.message.BaseMessage;
import com.prosilion.nostr.message.EventMessage;
import com.prosilion.nostr.user.Identity;
import lombok.NonNull;
import org.springframework.test.annotation.DirtiesContext;
import java.util.List;

@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
public abstract class BaseIntegrationTestDirtiesContextFixtures extends BaseTestFixtures {
  public BaseIntegrationTestDirtiesContextFixtures(@NonNull Identity superconductorInstanceIdentity) {
    super(superconductorInstanceIdentity);
  }

  public static List<EventIF> getEventIFs(List<BaseMessage> returnedBaseMessages) {
    return returnedBaseMessages.stream()
       .filter(EventMessage.class::isInstance)
       .map(EventMessage.class::cast)
       .map(EventMessage::getEvent)
       .toList();
  }
}
