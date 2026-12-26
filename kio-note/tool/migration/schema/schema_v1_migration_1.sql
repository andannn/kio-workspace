--
-- PostgreSQL database dump
--


-- Dumped from database version 17.12 (Debian 17.12-1.pgdg13+1)
-- Dumped by pg_dump version 18.3

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: note_blocks; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.note_blocks (
    id bigint NOT NULL,
    note_id bigint NOT NULL,
    type text NOT NULL,
    sort_order bigint NOT NULL,
    text_content text,
    image_url text
);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN id SET (pg_attver=40410616);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN note_id SET (pg_attver=40410616);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN type SET (pg_attver=40410616);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN sort_order SET (pg_attver=40410616);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN text_content SET (pg_attver=40410616);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN image_url SET (pg_attver=40410616);


--
-- Name: note_blocks_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.note_blocks_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: note_blocks_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.note_blocks_id_seq OWNED BY public.note_blocks.id;


--
-- Name: notes; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.notes (
    id bigint NOT NULL,
    title text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL,
    update_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY public.notes ALTER COLUMN id SET (pg_attver=40391336);
ALTER TABLE ONLY public.notes ALTER COLUMN title SET (pg_attver=40391336);
ALTER TABLE ONLY public.notes ALTER COLUMN create_at SET (pg_attver=40391336);
ALTER TABLE ONLY public.notes ALTER COLUMN update_at SET (pg_attver=40391336);


--
-- Name: notes_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.notes_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: notes_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.notes_id_seq OWNED BY public.notes.id;


--
-- Name: note_blocks id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.note_blocks ALTER COLUMN id SET DEFAULT nextval('public.note_blocks_id_seq'::regclass);


--
-- Name: notes id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notes ALTER COLUMN id SET DEFAULT nextval('public.notes_id_seq'::regclass);


--
-- Name: note_blocks note_blocks_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.note_blocks
    ADD CONSTRAINT note_blocks_pkey PRIMARY KEY (id);


--
-- Name: notes notes_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notes
    ADD CONSTRAINT notes_pkey PRIMARY KEY (id);


--
-- Name: idx_note_blocks_note_order; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_note_blocks_note_order ON public.note_blocks USING btree (note_id, sort_order);


--
-- Name: note_blocks note_blocks_note_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.note_blocks
    ADD CONSTRAINT note_blocks_note_id_fkey FOREIGN KEY (note_id) REFERENCES public.notes(id) ON DELETE CASCADE;


--
-- PostgreSQL database dump complete
--


