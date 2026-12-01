-- Business homepage sections for the published page with slug "home".
-- Section fields are columns on cms_page_sections.
-- Repeating item fields are jsonb in cms_page_section_items.data.
-- Re-running replaces the sections on that page. The page row is kept.

BEGIN;

INSERT INTO cms_pages (id, title, slug, status)
SELECT gen_random_uuid(), 'Home', 'home', 'published'
WHERE NOT EXISTS (
    SELECT 1 FROM cms_pages WHERE slug = 'home' AND "deletedAt" IS NULL
);

DELETE FROM cms_page_section_items
WHERE "sectionId" IN (
    SELECT id FROM cms_page_sections
    WHERE "pageId" = (SELECT id FROM cms_pages WHERE slug = 'home' AND "deletedAt" IS NULL)
);

DELETE FROM cms_page_section_includes
WHERE "sectionId" IN (
    SELECT id FROM cms_page_sections
    WHERE "pageId" = (SELECT id FROM cms_pages WHERE slug = 'home' AND "deletedAt" IS NULL)
);

DELETE FROM cms_page_section_details
WHERE "sectionId" IN (
    SELECT id FROM cms_page_sections
    WHERE "pageId" = (SELECT id FROM cms_pages WHERE slug = 'home' AND "deletedAt" IS NULL)
);

DELETE FROM cms_page_sections
WHERE "pageId" = (SELECT id FROM cms_pages WHERE slug = 'home' AND "deletedAt" IS NULL);

INSERT INTO cms_page_sections (
    id, "pageId", type, "sortOrder", kicker, title, body, image, "buttonLabel", "buttonHref", quote, attribution
)
SELECT
    section.id,
    page.id,
    section.type,
    section.sort_order,
    section.kicker,
    section.title,
    section.body,
    section.image,
    section.button_label,
    section.button_href,
    section.quote,
    section.attribution
FROM cms_pages page
CROSS JOIN (
    VALUES
        ('a1000000-0000-4000-8000-000000000001'::uuid, 'business-header'::varchar, 0, '0222 8899900'::varchar, NULL::varchar, '401 Broadway, 24th Floor, San Francisco'::varchar, NULL::varchar, NULL::varchar, NULL::varchar, NULL::varchar, NULL::varchar),
        ('a1000000-0000-4000-8000-000000000002'::uuid, 'business-slider', 1, NULL, NULL, NULL, NULL, 'PURCHASE NOW', 'https://1.envato.market/AL7Oj', 'HOW WE WORK', '/page/our-process'),
        ('a1000000-0000-4000-8000-000000000003'::uuid, 'business-about', 2, 'About company', 'We combine design, thinking and technical', NULL, NULL, 'Discover litho', '/', NULL, NULL),
        ('a1000000-0000-4000-8000-000000000004'::uuid, 'business-choose', 3, 'Why choose us', 'Beautifully handcrafted templates for your website', NULL, NULL, NULL, NULL, NULL, NULL),
        ('a1000000-0000-4000-8000-000000000005'::uuid, 'business-expertise', 4, 'Our expertise', 'We design brand, digital experience that engage the right customers', NULL, NULL, 'Discover litho', '/', NULL, NULL),
        ('a1000000-0000-4000-8000-000000000006'::uuid, 'business-tabs', 5, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL),
        ('a1000000-0000-4000-8000-000000000007'::uuid, 'business-services', 6, 'our premium services', 'Litho specializes in creativity design and innovative technology', NULL, NULL, NULL, NULL, NULL, NULL),
        ('a1000000-0000-4000-8000-000000000008'::uuid, 'business-video', 7, NULL, 'Beautifully simple handcrafted templates for your website', NULL, 'https://via.placeholder.com/1920x1100', NULL, 'https://www.youtube.com/embed/g0f_BRYJLJE?autoplay=1', 'unlimited power and customization', NULL),
        ('a1000000-0000-4000-8000-000000000009'::uuid, 'business-counters', 8, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL),
        ('a1000000-0000-4000-8000-00000000000a'::uuid, 'business-testimonials', 9, 'What people are saying', 'What our valuable customer are saying about us?', NULL, NULL, NULL, NULL, NULL, NULL),
        ('a1000000-0000-4000-8000-00000000000b'::uuid, 'business-clients', 10, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL),
        ('a1000000-0000-4000-8000-00000000000c'::uuid, 'business-blog', 11, 'Get the latest insights', 'Stay updated with the latest trends and business news', NULL, NULL, NULL, NULL, NULL, NULL),
        ('a1000000-0000-4000-8000-00000000000d'::uuid, 'business-footer', 12, NULL, 'Litho', 'We create digital experiences for brands companies by using creativity.', '/assets/img/webp/logo-gradient-sky-blue-pink-white.webp', NULL, NULL, NULL, NULL)
) AS section(id, type, sort_order, kicker, title, body, image, button_label, button_href, quote, attribution)
WHERE page.slug = 'home' AND page."deletedAt" IS NULL;

INSERT INTO cms_page_section_items (id, "sectionId", "sortOrder", data)
VALUES
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000001', 0, '{"icon":"fab fa-facebook-f","link":"https://www.facebook.com/"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000001', 1, '{"icon":"fab fa-dribbble","link":"https://dribbble.com/"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000001', 2, '{"icon":"fab fa-twitter","link":"https://twitter.com/"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000001', 3, '{"icon":"fab fa-instagram","link":"https://www.instagram.com/"}'),

    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000002', 0, '{"title":"Provide solutions to small agency","subtitle":"Delivering beautiful digital products","image":"https://via.placeholder.com/1920x900"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000002', 1, '{"title":"Start your online business today","subtitle":"Delivering beautiful digital products","image":"https://via.placeholder.com/1920x900"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000002', 2, '{"title":"The best way to promote business","subtitle":"Delivering beautiful digital products","image":"https://via.placeholder.com/1920x900"}'),

    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000003', 0, '{"icon":"line-icon-Money-Bag text-[#b7b7b7] text-[40px]","title":"Effective strategy","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor."}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000003', 1, '{"icon":"line-icon-Gear-2 text-[#b7b7b7] text-[40px]","title":"Powerfull customize","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor."}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000003', 2, '{"icon":"line-icon-Talk-Man text-[#b7b7b7] text-[40px]","title":"Customer satisfaction","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor."}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000003', 3, '{"icon":"line-icon-Cursor-Click2 text-[#b7b7b7] text-[40px]","title":"No coding required","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor."}'),

    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000004', 0, '{"subtitle":"Flexible","title":"Bundle of layout type different layout","image":"https://via.placeholder.com/915x716","buttonTitle":"Learn more","buttonLink":"/page/about-us"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000004', 1, '{"subtitle":"Unique","title":"We are delivering beautiful products","image":"https://via.placeholder.com/915x716","buttonTitle":"Learn more","buttonLink":"/page/about-us"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000004', 2, '{"subtitle":"Responsive","title":"True responsiveness modern responsive","image":"https://via.placeholder.com/915x716","buttonTitle":"Learn more","buttonLink":"/page/about-us"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000004', 3, '{"subtitle":"Modern","title":"Beautiful and modern latest page builder","image":"https://via.placeholder.com/915x716","buttonTitle":"Learn more","buttonLink":"/page/about-us"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000004', 4, '{"subtitle":"Flexible","title":"Bundle of layout type different layout","image":"https://via.placeholder.com/915x716","buttonTitle":"Learn more","buttonLink":"/page/about-us"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000004', 5, '{"subtitle":"Unique","title":"We are delivering beautiful products","image":"https://via.placeholder.com/915x716","buttonTitle":"Learn more","buttonLink":"/page/about-us"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000004', 6, '{"subtitle":"Responsive","title":"True responsiveness modern responsive","image":"https://via.placeholder.com/915x716","buttonTitle":"Learn more","buttonLink":"/page/about-us"}'),

    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000005', 0, '{"percentage":"92","title":"Innovative solutions","content":"Lorem ipsum is simply dummy text of the printing and type."}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000005', 1, '{"percentage":"90","title":"Marketing strategy","content":"Lorem ipsum is simply dummy text of the printing and type."}'),

    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000006', 0, '{"tabTitle":"PLANNING","subtitle":"MODERNIZED REDESIGN","title":"Business planning","image":"https://via.placeholder.com/800x625","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor incididunt ut labore et dolore magna ut enim ad minim veniam nostrud exercitation ullamco laboris nisi ut aliquip ex ea commodo consequat.","buttonTitle":"Discover Litho","buttonLink":"/"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000006', 1, '{"tabTitle":"RESEARCH","subtitle":"INNOVATIVE SOLUTIONS","title":"Business research","image":"https://via.placeholder.com/800x625","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor incididunt ut labore et dolore magna ut enim ad minim veniam nostrud exercitation ullamco laboris nisi ut aliquip ex ea commodo consequat.","buttonTitle":"Discover Litho","buttonLink":"/"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000006', 2, '{"tabTitle":"TARGET","subtitle":"MODERNIZED REDESIGN","title":"Business target","image":"https://via.placeholder.com/800x625","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor incididunt ut labore et dolore magna ut enim ad minim veniam nostrud exercitation ullamco laboris nisi ut aliquip ex ea commodo consequat.","buttonTitle":"Discover Litho","buttonLink":"/"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000006', 3, '{"tabTitle":"CAMPAIGN","subtitle":"INNOVATIVE SOLUTIONS","title":"Business campaign","image":"https://via.placeholder.com/800x625","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor incididunt ut labore et dolore magna ut enim ad minim veniam nostrud exercitation ullamco laboris nisi ut aliquip ex ea commodo consequat.","buttonTitle":"Discover Litho","buttonLink":"/"}'),

    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000007', 0, '{"icon":"line-icon-Navigation-LeftWindow text-gradient bg-gradient-to-r from-[#556fff] via-[#e05fc4] to-[#ff798e]","title":"Powerfull theme options","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor incididunt ut labore et dolore."}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000007', 1, '{"icon":"line-icon-Cursor-Click2 text-gradient bg-gradient-to-r from-[#556fff] via-[#e05fc4] to-[#ff798e]","title":"Unlimited layouts and styles","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor incididunt ut labore et dolore."}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000007', 2, '{"icon":"line-icon-Archery-2 text-gradient bg-gradient-to-r from-[#556fff] via-[#e05fc4] to-[#ff798e]","title":"Developing an effective strategy","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor incididunt ut labore et dolore."}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000007', 3, '{"icon":"line-icon-Female text-gradient bg-gradient-to-r from-[#556fff] via-[#e05fc4] to-[#ff798e]","title":"Automated testing and support","content":"Lorem ipsum dolor sit amet consectetur adipiscing elit do eiusmod tempor incididunt ut labore et dolore."}'),

    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000009', 0, '{"number":"2500","label":"WORKING HOURS"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000009', 1, '{"number":"3250","label":"PHOTO CAPTURE"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000009', 2, '{"number":"2800","label":"WORK COMPLETED"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-000000000009', 3, '{"number":"2750","label":"TELEPHONIC TALK"}'),

    (gen_random_uuid(), 'a1000000-0000-4000-8000-00000000000a', 0, '{"name":"Herman Miller","designation":"ThemeZaa Design","content":"Lorem ipsum dolor amet consectetur do tempor incididunt labore et dolore magna nostrud exercitation ullamco.","image":"https://via.placeholder.com/125x125"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-00000000000a', 1, '{"name":"Jeremy Girard","designation":"Microsoft Corporation","content":"Lorem ipsum dolor amet consectetur do tempor incididunt labore et dolore magna nostrud exercitation ullamco.","image":"https://via.placeholder.com/125x125"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-00000000000a', 2, '{"name":"Alexander Harvard","designation":"ThemeZaa Design","content":"Lorem ipsum dolor amet consectetur do tempor incididunt labore et dolore magna nostrud exercitation ullamco.","image":"https://via.placeholder.com/125x125"}'),

    (gen_random_uuid(), 'a1000000-0000-4000-8000-00000000000b', 0, '{"image":"https://via.placeholder.com/300x86","link":""}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-00000000000b', 1, '{"image":"https://via.placeholder.com/300x86","link":""}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-00000000000b', 2, '{"image":"https://via.placeholder.com/300x86","link":""}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-00000000000b', 3, '{"image":"https://via.placeholder.com/300x86","link":""}'),

    (gen_random_uuid(), 'a1000000-0000-4000-8000-00000000000d', 0, '{"title":"company","links":"About company|/page/about-us\nCompany services|/page/our-services\nJob opportunities|/page/our-team\nContact us|/page/contact-classic"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-00000000000d', 1, '{"title":"customer","links":"Client support|/page/faq-s\nPricing packages|/page/pricing-packages\nCompany history|/page/our-story\nOur process|/page/our-process"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-00000000000d', 2, '{"title":"Additional","links":"Our story|/page/our-story\nWho we are|/page/who-we-are\nOur process|/page/our-process\nLatest news|/page/latest-news"}'),
    (gen_random_uuid(), 'a1000000-0000-4000-8000-00000000000d', 3, '{"title":"Services","links":"Brand experience|/page/our-services\ne-Commerce website|/page/our-services\nContent writing|/page/our-services\nMarketing strategy|/page/our-services"}');

COMMIT;
