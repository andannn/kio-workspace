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
-- Name: notes; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.notes (
    id bigint NOT NULL,
    title text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL,
    update_at timestamp with time zone DEFAULT now() NOT NULL,
    user_id bigint NOT NULL,
    note_folder_id bigint,
    tags text[] DEFAULT '{}'::text[] NOT NULL,
    delete_at timestamp with time zone
);
ALTER TABLE ONLY public.notes ALTER COLUMN id SET (pg_attver=35887816);
ALTER TABLE ONLY public.notes ALTER COLUMN title SET (pg_attver=35887816);
ALTER TABLE ONLY public.notes ALTER COLUMN create_at SET (pg_attver=35887816);
ALTER TABLE ONLY public.notes ALTER COLUMN update_at SET (pg_attver=35887816);
ALTER TABLE ONLY public.notes ALTER COLUMN user_id SET (pg_attver=35971144);
ALTER TABLE ONLY public.notes ALTER COLUMN note_folder_id SET (pg_attver=36010360);
ALTER TABLE ONLY public.notes ALTER COLUMN tags SET (pg_attver=36017392);
ALTER TABLE ONLY public.notes ALTER COLUMN delete_at SET (pg_attver=36021008);


--
-- Name: active_notes; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.active_notes AS
 SELECT id,
    title,
    create_at,
    update_at,
    user_id,
    note_folder_id,
    tags,
    delete_at
   FROM public.notes
  WHERE (delete_at IS NULL);


--
-- Name: note_blocks; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.note_blocks (
    id bigint NOT NULL,
    note_id bigint NOT NULL,
    type text NOT NULL,
    sort_order bigint NOT NULL,
    text_content text,
    image_url text,
    checked boolean DEFAULT false NOT NULL,
    indent integer DEFAULT 0 NOT NULL
);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN id SET (pg_attver=35907120);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN note_id SET (pg_attver=35907120);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN type SET (pg_attver=35907120);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN sort_order SET (pg_attver=35907120);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN text_content SET (pg_attver=35907120);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN image_url SET (pg_attver=35907120);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN checked SET (pg_attver=35981816);
ALTER TABLE ONLY public.note_blocks ALTER COLUMN indent SET (pg_attver=36019208);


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
-- Name: note_folders; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.note_folders (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    folder_name text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY public.note_folders ALTER COLUMN id SET (pg_attver=35988704);
ALTER TABLE ONLY public.note_folders ALTER COLUMN user_id SET (pg_attver=35988704);
ALTER TABLE ONLY public.note_folders ALTER COLUMN folder_name SET (pg_attver=35988704);
ALTER TABLE ONLY public.note_folders ALTER COLUMN create_at SET (pg_attver=35988704);


--
-- Name: note_folders_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.note_folders_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: note_folders_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.note_folders_id_seq OWNED BY public.note_folders.id;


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
-- Name: sessions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sessions (
    id text NOT NULL,
    user_id bigint NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY public.sessions ALTER COLUMN id SET (pg_attver=35954576);
ALTER TABLE ONLY public.sessions ALTER COLUMN user_id SET (pg_attver=35954576);
ALTER TABLE ONLY public.sessions ALTER COLUMN create_at SET (pg_attver=35954576);


--
-- Name: users; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.users (
    id bigint NOT NULL,
    username text NOT NULL,
    password_hash text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY public.users ALTER COLUMN id SET (pg_attver=35936912);
ALTER TABLE ONLY public.users ALTER COLUMN username SET (pg_attver=35936912);
ALTER TABLE ONLY public.users ALTER COLUMN password_hash SET (pg_attver=35936912);
ALTER TABLE ONLY public.users ALTER COLUMN create_at SET (pg_attver=35936912);


--
-- Name: users_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.users_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: users_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.users_id_seq OWNED BY public.users.id;


--
-- Name: note_blocks id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.note_blocks ALTER COLUMN id SET DEFAULT nextval('public.note_blocks_id_seq'::regclass);


--
-- Name: note_folders id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.note_folders ALTER COLUMN id SET DEFAULT nextval('public.note_folders_id_seq'::regclass);


--
-- Name: notes id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notes ALTER COLUMN id SET DEFAULT nextval('public.notes_id_seq'::regclass);


--
-- Name: users id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users ALTER COLUMN id SET DEFAULT nextval('public.users_id_seq'::regclass);


--
-- Name: note_blocks note_blocks_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.note_blocks
    ADD CONSTRAINT note_blocks_pkey PRIMARY KEY (id);


--
-- Name: note_folders note_folders_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.note_folders
    ADD CONSTRAINT note_folders_pkey PRIMARY KEY (id);


--
-- Name: notes notes_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notes
    ADD CONSTRAINT notes_pkey PRIMARY KEY (id);


--
-- Name: sessions sessions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sessions
    ADD CONSTRAINT sessions_pkey PRIMARY KEY (id);


--
-- Name: users users_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_pkey PRIMARY KEY (id);


--
-- Name: users users_username_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_username_key UNIQUE (username);


--
-- Name: idx_note_blocks_note_order; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_note_blocks_note_order ON public.note_blocks USING btree (note_id, sort_order);


--
-- Name: idx_notes_delete_at; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_notes_delete_at ON public.notes USING btree (delete_at) WHERE (delete_at IS NOT NULL);


--
-- Name: idx_notes_user_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_notes_user_id ON public.notes USING btree (user_id);


--
-- Name: notes fk_note_folder_id; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notes
    ADD CONSTRAINT fk_note_folder_id FOREIGN KEY (note_folder_id) REFERENCES public.note_folders(id) ON DELETE SET NULL;


--
-- Name: notes fk_notes_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notes
    ADD CONSTRAINT fk_notes_user FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: note_blocks note_blocks_note_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.note_blocks
    ADD CONSTRAINT note_blocks_note_id_fkey FOREIGN KEY (note_id) REFERENCES public.notes(id) ON DELETE CASCADE;


--
-- Name: note_folders note_folders_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.note_folders
    ADD CONSTRAINT note_folders_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: sessions sessions_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sessions
    ADD CONSTRAINT sessions_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- PostgreSQL database dump complete
--


