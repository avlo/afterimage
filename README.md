```java
               _//  _//                                                                 
             _/     _//                    _/                                           
    _//    _/_/ _/_/_/ _/   _//    _/ _///    _/// _// _//    _//       _//      _//    
  _//  _//   _//    _//   _/   _//  _//   _//  _//  _/  _// _//  _//  _//  _// _/   _// 
 _//   _//   _//    _//  _///// _// _//   _//  _//  _/  _//_//   _// _//   _//_///// _//
 _//   _//   _//    _//  _/         _//   _//  _//  _/  _//_//   _//  _//  _//_/        
   _// _///  _//     _//   _////   _///   _// _///  _/  _//  _// _///     _//   _////   
                                                                       _//
```
# a reputation relay mesh network  

![AfterImage Mesh-Network Topography](afterimage-network-diagram.png "AfterImage Mesh-Network Topography")

AfterImage is a <abbr title="reputation continuity and uninterrupted scoring whether relays are added or removed">fault-tolerant</abbr> reputation relay mesh network.  It utilizes JSON Nostr <a href="https://github.com/nostr-protocol/nips/blob/master/58.md#badge-definition-event">Badge Definition Events</a>  to calculate reputation scores for public-key events, aggregating all event history scoring across the network.

Reputation definition formulae and/or functions are <a href="#reputation-formulae-functions">definable by any AfterImage user</a>.

Reputation scores are available to any web-client querying JSON Nostr <a href="https://github.com/nostr-protocol/nips/blob/master/58.md">Badge Award Events</a>.

----

### Normal/Production Mode Instructions:
#### Confirm docker requirements

    $ docker --version
>     Docker version 27.5.0
    $ docker compose version
>     Docker Compose version v2.32.4

(Download links for the above)
- [Docker](https://hub.docker.com/_/docker) 27.5.0
- [Docker Compose](https://docs.docker.com/compose/install/) v2.32.4

_(note: Confirmed compatible with Docker 27.0.3 and Docker Compose version v2.28.1 or higher.  Earlier versions are at the liability of the developer/administrator)_

----

#### Download Superconductor Docker Image from [hub.docker](https://hub.docker.com/repository/docker/avlo/afterimage-app/tags)
    $ docker pull avlo/afterimage-nostr-reputation-relay:1.4.1

----

#### Configure AfterImage security level, 3 options:

<details>
  <summary>Highest | SSL Certificate (WSS/HTTPS)</summary>
  <ul>
    <li><a href="https://www.websitebuilderexpert.com/building-websites/how-to-get-an-ssl-certificate/">Obtain</a> an SSL certificate</li>
    <li><a href="https://www.baeldung.com/java-import-cer-certificate-into-keystore">Install</a> the certificate</li>
    <li>Download <a href="src/main/resources/application-prod_wss.properties.properties">application-prod_wss.properties</a> file & configure <a href="src/main/resources/application-prod_wss.properties.properties?plain=1#L6,8,L11-L15"> SSL settings</a></li>
    <li>Download <a href="docker-compose-prod_wss.yml">docker-compose-prod_wss.yml</a> file <i>(and optionally <a href="docker-compose-prod_wss.yml?plain=1#L10,32,L36-L37">edit relevant parameters</a> as applicable)</i></li>
  </ul>
</details>

<details>
  <summary>Medium | Self-Signed Certificate (WSS/HTTPS)</summary>
  <ul>
    <li><a href="https://www.baeldung.com/openssl-self-signed-cert">Create </a>a Self-Signed Certificate</li>
	<li><a href="https://www.baeldung.com/java-import-cer-certificate-into-keystore">Install</a> the certificate</li>
	<li>Download <a href="src/main/resources/application-prod_wss.properties.properties">application-prod_wss.properties</a> file & configure <a href="src/main/resources/application-prod_wss.properties.properties?plain=1#L6,8,L11-L15"> SSL settings</a></li>
    <li>Download <a href="docker-compose-prod_wss.yml">docker-compose-prod_wss.yml</a> file <i>(and optionally <a href="docker-compose-prod_wss.yml?plain=1#L10,32,L36-L37">edit relevant parameters</a> as applicable)</i></li>
  </ul>
</details> 

<details>
  <summary>Lowest | Non-secure / Non-encrypted (WS/HTTP)</summary>
  <ul>
    <li>Security-related configuration(s) not required</li>
    <li>Download <a href="docker-compose-prod_ws.yml">docker-compose-prod_ws.yml</a> file <i>(and optionally <a href="docker-compose-prod_ws.yml?plain=1#L10,32,L36-L37">edit relevant parameters</a> as applicable)</i></li>
  </ul>
</details>

----

#### Run AfterImage

<details>
  <summary>WSS/HTTPS</summary>  

run without logging:

    docker compose -f docker-compose-prod_wss.yml up 

run with container logging displayed to console:  

    docker compose -f docker-compose-prod_wss.yml up --abort-on-container-failure --attach-dependencies

run with docker logging displayed to console:  

    docker compose -f docker-compose-prod_wss.yml up -d && dcls | grep 'afterimage-app' | awk '{print $1}' | xargs docker logs -f
</details> 

<details>
  <summary>WS/HTTP</summary>  

run without logging:

    docker compose -f docker-compose-prod_ws.yml up 

run with container logging displayed to console:

    docker compose -f docker-compose-prod_ws.yml up --abort-on-container-failure --attach-dependencies

run with docker logging displayed to console:

    docker compose -f docker-compose-prod_ws.yml up -d && dcls | grep 'afterimage-app' | awk '{print $1}' | xargs docker logs -f
</details> 

----

##### Stop AfterImage

<details>
  <summary>WSS/HTTPS</summary>

    docker compose -f docker-compose-prod_wss.yml stop afterimage-app afterimage-db
</details> 

<details>
  <summary>WS/HTTP</summary>  

    docker compose -f docker-compose-prod_ws.yml stop afterimage-app afterimage-db
</details>

----  

##### Remove AfterImage docker containers

<details>
  <summary>WSS/HTTPS</summary>

    docker compose -f docker-compose-prod_wss.yml down --remove-orphans
</details> 

<details>
  <summary>WS/HTTP</summary>  

    docker compose -f docker-compose-prod_ws.yml down --remove-orphans
</details>

<hr style="border:2px solid grey">

### AfterImage Event Types

<a name="reputation-formulae-functions"></a>

<details><summary>Reputation formulae / functions</summary>
<blockquote>

Formula Events determine how scoring occurs.  Each event must:
- be of kind type `30078`
- contain a unique `"d" tag`
- contain a unique `"a" tag`, referencing an existing event `Kind:30009 Badge Definition Event` (including source relay URL)
- `content` must be either a formula or function 

```java
{
  ...
  "kind": 30078,
  "tags": [
    ["d", "<UUID>"], // user_defined_unique_identifier
    ["a", "30009:<badge_definition_creator_public_key>:<badge_definition_unique_identifier>", "<badge_definition_unique_identifier_relay_url>"],
    ...
    ["relay", "<formula_relay_url>"],
  ]
   "content": "<formula>"   
  ...
}
```

<details>
  <summary>example, upvote formula</summary>

```java
{
  ...
  "kind": 30078,
  "tags": [
    ["d", "<my_upvote_formula_uuid>"],
    ["a", "30009:<badge_definition_creator_public_key>:<a_badge_definition_unique_identifier>", "<badge_definition_unique_identifier_relay_url>"],
    ...
    ["relay", "<formula_relay_url>"],
  ]
   "content": "+1"
  ...
}
```

</details>

<details>
  <summary>example, downvote formula</summary>

```java
{
  ...
  "kind": 30078,
  "tags": [
    ["d", "<my_downvote_formula_uuid>"],
    ["a", "30009:<badge_definition_creator_public_key>:<another_badge_definition_unique_identifier>", "<badge_definition_unique_identifier_relay_url>"],
    ...
    ["relay", "<formula_relay_url>"],
  ]
   "content": "-1"   
  ...
}
```

</details>

</blockquote>
</details>

----
<details><summary>Nostr relay discovery (reputation-input event sources)</summary>
<blockquote>

Upon receiving a [NIP-51 Search Relays](https://github.com/nostr-protocol/nips/blob/master/51.md#standard-lists) `Kind:10007` JSON event containing one or more nostr-relays:


```java
{
  ...
  "kind": 10007,
  "tags": [
    ["relay", "<NOSTR_RELAY_1_URL>"],
    ["relay", "<NOSTR_RELAY_2_URL>"],
    ...
    ["relay", "<NOSTR_RELAY_N_URL>"],
  ]        
  ...
}
```
AfterImage monitors those relays for [NIP-58 Badge Award](https://github.com/nostr-protocol/nips/blob/master/58.md#example-of-badge-award-event) `Kind:8` events as input to its reputation function.    

</blockquote>
</details>

----
<details><summary>Nostr AfterImage relay discovery</summary>
<blockquote>

Upon receiving a [NIP-51 Relay Sets](https://github.com/nostr-protocol/nips/blob/master/51.md#sets) `Kind:30002` JSON event containing one or more AfterImage nostr-relays:


```java
{
  ...
  "kind": 30002,
  "tags": [
    ["relay", "<AFTERIMAGE_NOSTR_RELAY_1_URL>"],
    ["relay", "<AFTERIMAGE_NOSTR_RELAY_2_URL>"],
    ...
    ["relay", "<AFTERIMAGE_NOSTR_RELAY_n_URL>"],
  ]        
  ...
}
```
AfterImage monitors those relays for [NIP-51 Follow Sets](https://github.com/nostr-protocol/nips/blob/master/51.md#sets) `Kind:30000` events as input to its relay-mesh network function.

</blockquote>
</details>

----

<details><summary>Web Client public-key reputation score submission request</summary>
<blockquote>

Upon receiving a Nostr [NIP-58 Badge Award](https://github.com/nostr-protocol/nips/blob/master/58.md#badge-award-event) JSON request with the following request filters:

```java
[
  "REQ",
  "<SUBSCRIPTION_ID>", 
  {
    "kinds":[8]
    '#p': ["<REPUTATION_RECIPIENT_PUBKEY>"],
    '#d': [<REPUTATION_DEFINITION>]
  }
]
```

AfterImage then applies a [reputation definition calculation](src/main/java/com/prosilion/afterimage/calculator/UnitReputationCalculator.java), returning the reputation recipient's cumulative reputation score (in [NIP-58 Badge Definition Event](https://github.com/nostr-protocol/nips/blob/master/58.md#badge-definition-event) format) as follows:

```java
{
  ...
  "kind": 8,
  "pubkey": "<AFTERIMAGE_RELAY_PUBKEY>",
  "tags": [
    ["a", "30009:<AFTERIMAGE_RELAY_PUBKEY>:REPUTATION_DEFINITION"],
    ["p", "<REPUTATION_RECIPIENT_PUBKEY>"]
  ]
  "content": "<reputation_score>"
  ...
}
```

</blockquote>
</details>

<hr style="border:2px solid grey">

### Reputation permanence
Afterimage reputation events adhere to [NIP-58 Award Badge Specification](https://github.com/nostr-protocol/nips/blob/master/58.md#badges)- and as such- are hisotircally immutable.

<hr style="border:2px solid grey">

#### [Development Mode Instructions](DEVELOPMENT.md)
