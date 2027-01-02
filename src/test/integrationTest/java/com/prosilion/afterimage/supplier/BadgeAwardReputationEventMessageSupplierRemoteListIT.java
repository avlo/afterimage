//package com.prosilion.afterimage.supplier;
//
//import com.prosilion.afterimage.config.ScOneAimgSameRelayTestConfig;
//import com.prosilion.nostr.NostrException;
//import com.prosilion.nostr.user.Identity;
//import com.prosilion.superconductor.base.cache.CacheServiceIF;
//import io.github.tobi.laa.spring.boot.embedded.redis.RedisFlushAll;
//import io.github.tobi.laa.spring.boot.embedded.redis.standalone.EmbeddedRedisStandalone;
//import lombok.NonNull;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
//import org.springframework.context.annotation.Import;
//import org.springframework.test.context.ActiveProfiles;
//
//@EmbeddedRedisStandalone
//@RedisFlushAll(mode = RedisFlushAll.Mode.NEVER)
//@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
//@ActiveProfiles("test")
//@Import(ScOneAimgSameRelayTestConfig.class)
//public class BadgeAwardReputationEventMessageSupplierRemoteListIT extends AbstractBadgeAwardReputationEventMessageSupplierRemoteListIT {
//  @Autowired
//  BadgeAwardReputationEventMessageSupplierRemoteListIT(
//     @NonNull Identity superconductorInstanceIdentity,
//     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
////     @NonNull @Value("${superconductor.relay.url.three}") String superconductorRelayUrlThree,
//     @NonNull CacheServiceIF cacheServiceIF) throws NostrException {
//    super(superconductorInstanceIdentity, superconductorRelayUrl, superconductorRelayUrl, cacheServiceIF);
//  }
//}
