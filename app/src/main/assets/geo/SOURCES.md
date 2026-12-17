# Tehran GeoLite v1

140 approximate named reference points, not official neighborhood centroids or street-network distances. Source observations: https://github.com/mhndev/iran-geography (individual blob SHAs in tehran_reference.json). The nationwide locations are based on the 2026-11-24 Geofabrik Iran OpenStreetMap extract; upstream credits OSM for Tehran junctions and selected landmarks. Square reference coordinates are factual location observations. OSM-derived data: © OpenStreetMap contributors, Open Database License (ODbL) 1.0, https://www.openstreetmap.org/copyright and https://opendatacommons.org/licenses/odbl/1-0/. The derived reference dataset is available in this repository under ODbL 1.0 for its OSM-derived data; no claim that the upstream repository as a whole is licensed under ODbL.

Generation: match normalized neighborhood/address labels to named landmarks, areas of junctions, exact street-name matches, and square reference names. Aggregate coordinates using medians; reject groups with any observation more than 2 km from median, round to 5 decimals. Excluded 39 spatially inconsistent groups: محلاتی، سیزده آبان، ظفر، ابوذر، فردوس، توحید، کارون، باغ فیض، شکوفه، ایران، ازگل، بهارستان، اندیشه، صفا، شاهین، کوهسار، مهران، کاج، فردوسی، بهار، حافظ، بهشتی، ملاصدرا، شورا، بهاران، پرواز، سهروردی، خرمشهر، گلچین، کوثر، سئول، پردیس، هفده شهریور، شریعتی، تختی، دروس، پاسداران، میرداماد، آفریقا. No personal coordinates or user aliases.

## v2 additions
جردن، عباس آباد (بهشتی)، جنت آباد، جنت آباد جنوبی، جنت آباد مرکزی، جنت آباد شمالی، میرداماد، ملاصدرا، سهروردی، ظفر، شریعتی، شهرک غرب، مطهری، پاسداران، فلسطین، جمهوری، اشرفی اصفهانی، ستارخان، کارگر شمالی، دماوند، نیایش، کامرانیه، خالد اسلامبولی، قائم مقام فراهانی، سرو، کاشانی، تهران ویلا
Each new point carries the exact source reference. Long road names use a representative junction, not a centroid; alias labels are curated. Existing point identifiers preserved. No private data.

## v3 correction
Almahdi (District 5) now uses the named OSM neighborhood node https://www.openstreetmap.org/node/5637867282 (35.77414, 51.32798, verified via https://mapcarta.com/N5637867282). The previous point was not in District 5. Stable ID retained. Other reference points have not been comprehensively audited.

## v4 reference-data quality corrections
Three erroneous reference points corrected using explicitly identified public neighborhood nodes and a street reference (individual source links are in the asset). The remaining reference set is not comprehensively validated. A preliminary name-based comparison against public neighborhood boundaries identified additional ambiguous labels; a mismatch alone is insufficient to identify a correct point. No boundary geometry is included or redistributed. Stable IDs retained. Distances remain estimates, not road routing.

## v5 reference-data additions
Add Amir Abad and Saeei neighborhood nodes and the Tavanir (Shahid Abbaspour) square reference, and replace the Abbas Abad / Beheshti intersection proxy with its named District 7 neighborhood node. Keep the existing Haft Tir and Almahdi IDs and all user-defined mappings. Each new or changed point includes its source in the asset. A square or neighborhood node is only a representative point. Distances are estimates using the user's existing configurable factor, not actual road routing.
