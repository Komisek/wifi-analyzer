# Channel recommendations

The Channels tab scores candidate channels from 0 (crowded) to 100 (clear). Higher is better. The engine lives in `ChannelRecommendationEngine`.

## Which networks count as interference

For a band, the engine starts with every scanned network on that band.

If the phone is connected on the **same** band, the user’s own radios are removed so the current AP is not treated as interference against itself. A scanned network is treated as “own” when any of these is true:

1. Its BSSID matches the connected BSSID.
2. It is on the same channel and the BSSIDs look co-located (same last five MAC octets, often differing only in the locally administered bit).
3. It is on the same channel and the SSID matches the connected SSID.

If the BSSID or SSID is redacted by Android, those checks that need the missing value are skipped.

If the phone is connected on a **different** band, every network on the viewed band still counts, and the UI shows a note that recommendations are for the selected band.

## Candidate channels

| Band | Channels evaluated |
| --- | --- |
| 2.4 GHz | 1–13 |
| 5 GHz | Valid 20 MHz channels from the frequency table (including DFS) |
| 6 GHz | Preferred Scanning Channels (PSC): 5, 21, 37, … |

If the connected channel is missing from that list, it is added so the current channel can still be scored.

The default target width for scoring is 20 MHz.

## Score

If no interfering networks remain, the score is 100.

Otherwise each overlapping network contributes:

```
interference = overlap × rssiWeight × coChannelPenalty
```

- **overlap** is the fraction of the candidate channel span covered by the other network, using both channel widths (`FrequencyChannelMapper.calculateOverlap`).
- **rssiWeight** maps RSSI from −100…−20 dBm onto 0…1, then raises it to the power 1.5 so stronger neighbors hurt more.
- **coChannelPenalty** is 1.5 when the neighbor sits on the same primary channel, otherwise 1.0.

Total interference is summed, then:

```
score = 100 × (1 − min(1, totalInterference / 3))
```

Bonuses, capped at 100:

- +5 on 2.4 GHz channels 1, 6, and 11
- +3 on 6 GHz PSC channels

## What the UI shows

Recommendations are sorted by score (descending), then channel number. The list shows the top five. If the current channel is outside that top five, it is appended so you can still compare it.

When connected on the viewed band, a verdict compares the current channel with the best one. A difference of 5 points or less is treated as “already optimal.”

DFS channels on 5 GHz and PSC channels on 6 GHz are labeled. DFS can be vacated when radar is detected; PSC channels are the ones clients prefer to scan on 6 GHz.

## Limits

The score uses the latest scan snapshot and advertised channel width. It does not measure airtime utilization, retry rates, or hidden-node traffic. Treat it as a planning aid when choosing a channel on the access point, not as a guarantee of throughput.
