ALTER TABLE cms_page_section_items
    ADD COLUMN IF NOT EXISTS data JSONB NOT NULL DEFAULT '{}'::jsonb;

DO $$
DECLARE
    row record;
    parsed jsonb;
BEGIN
    FOR row IN
        SELECT id, title, body, question, answer
        FROM cms_page_section_items
    LOOP
        parsed := NULL;
        IF row.body IS NOT NULL AND left(btrim(row.body), 1) = '{' THEN
            BEGIN
                parsed := row.body::jsonb;
            EXCEPTION WHEN others THEN
                parsed := NULL;
            END;
        END IF;
        IF parsed IS NULL OR jsonb_typeof(parsed) <> 'object' THEN
            parsed := jsonb_strip_nulls(jsonb_build_object(
                'title', NULLIF(row.title, ''),
                'body', NULLIF(row.body, ''),
                'question', NULLIF(row.question, ''),
                'answer', NULLIF(row.answer, '')
            ));
        END IF;
        UPDATE cms_page_section_items SET data = parsed WHERE id = row.id;
    END LOOP;
END $$;

ALTER TABLE cms_page_section_items
    DROP COLUMN title,
    DROP COLUMN body,
    DROP COLUMN question,
    DROP COLUMN answer;
