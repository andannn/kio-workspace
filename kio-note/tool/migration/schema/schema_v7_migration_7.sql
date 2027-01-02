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

--
-- Name: note; Type: SCHEMA; Schema: -; Owner: -
--

CREATE SCHEMA note;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: notes; Type: TABLE; Schema: note; Owner: -
--

CREATE TABLE note.notes (
    id bigint NOT NULL,
    title text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL,
    update_at timestamp with time zone DEFAULT now() NOT NULL,
    user_id bigint NOT NULL,
    note_folder_id bigint,
    tags text[] DEFAULT '{}'::text[] NOT NULL,
    delete_at timestamp with time zone
);
ALTER TABLE ONLY note.notes ALTER COLUMN id SET (pg_attver=30919352);
ALTER TABLE ONLY note.notes ALTER COLUMN title SET (pg_attver=30919352);
ALTER TABLE ONLY note.notes ALTER COLUMN create_at SET (pg_attver=30919352);
ALTER TABLE ONLY note.notes ALTER COLUMN update_at SET (pg_attver=30919352);
ALTER TABLE ONLY note.notes ALTER COLUMN user_id SET (pg_attver=31002592);
ALTER TABLE ONLY note.notes ALTER COLUMN note_folder_id SET (pg_attver=31041832);
ALTER TABLE ONLY note.notes ALTER COLUMN tags SET (pg_attver=31048864);
ALTER TABLE ONLY note.notes ALTER COLUMN delete_at SET (pg_attver=31052456);


--
-- Name: active_notes; Type: VIEW; Schema: note; Owner: -
--

CREATE VIEW note.active_notes AS
 SELECT id,
    title,
    create_at,
    update_at,
    user_id,
    note_folder_id,
    tags,
    delete_at
   FROM note.notes
  WHERE (delete_at IS NULL);


--
-- Name: note_blocks; Type: TABLE; Schema: note; Owner: -
--

CREATE TABLE note.note_blocks (
    id bigint NOT NULL,
    note_id bigint NOT NULL,
    type text NOT NULL,
    sort_order bigint NOT NULL,
    text_content text,
    image_url text,
    checked boolean DEFAULT false NOT NULL,
    indent integer DEFAULT 0 NOT NULL
);
ALTER TABLE ONLY note.note_blocks ALTER COLUMN id SET (pg_attver=30938632);
ALTER TABLE ONLY note.note_blocks ALTER COLUMN note_id SET (pg_attver=30938632);
ALTER TABLE ONLY note.note_blocks ALTER COLUMN type SET (pg_attver=30938632);
ALTER TABLE ONLY note.note_blocks ALTER COLUMN sort_order SET (pg_attver=30938632);
ALTER TABLE ONLY note.note_blocks ALTER COLUMN text_content SET (pg_attver=30938632);
ALTER TABLE ONLY note.note_blocks ALTER COLUMN image_url SET (pg_attver=30938632);
ALTER TABLE ONLY note.note_blocks ALTER COLUMN checked SET (pg_attver=31013264);
ALTER TABLE ONLY note.note_blocks ALTER COLUMN indent SET (pg_attver=31050680);


--
-- Name: note_blocks_id_seq; Type: SEQUENCE; Schema: note; Owner: -
--

CREATE SEQUENCE note.note_blocks_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: note_blocks_id_seq; Type: SEQUENCE OWNED BY; Schema: note; Owner: -
--

ALTER SEQUENCE note.note_blocks_id_seq OWNED BY note.note_blocks.id;


--
-- Name: note_folders; Type: TABLE; Schema: note; Owner: -
--

CREATE TABLE note.note_folders (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    folder_name text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY note.note_folders ALTER COLUMN id SET (pg_attver=31020152);
ALTER TABLE ONLY note.note_folders ALTER COLUMN user_id SET (pg_attver=31020152);
ALTER TABLE ONLY note.note_folders ALTER COLUMN folder_name SET (pg_attver=31020152);
ALTER TABLE ONLY note.note_folders ALTER COLUMN create_at SET (pg_attver=31020152);


--
-- Name: note_folders_id_seq; Type: SEQUENCE; Schema: note; Owner: -
--

CREATE SEQUENCE note.note_folders_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: note_folders_id_seq; Type: SEQUENCE OWNED BY; Schema: note; Owner: -
--

ALTER SEQUENCE note.note_folders_id_seq OWNED BY note.note_folders.id;


--
-- Name: notes_id_seq; Type: SEQUENCE; Schema: note; Owner: -
--

CREATE SEQUENCE note.notes_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: notes_id_seq; Type: SEQUENCE OWNED BY; Schema: note; Owner: -
--

ALTER SEQUENCE note.notes_id_seq OWNED BY note.notes.id;


--
-- Name: sessions; Type: TABLE; Schema: note; Owner: -
--

CREATE TABLE note.sessions (
    id text NOT NULL,
    user_id bigint NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY note.sessions ALTER COLUMN id SET (pg_attver=30986048);
ALTER TABLE ONLY note.sessions ALTER COLUMN user_id SET (pg_attver=30986048);
ALTER TABLE ONLY note.sessions ALTER COLUMN create_at SET (pg_attver=30986048);


--
-- Name: users; Type: TABLE; Schema: note; Owner: -
--

CREATE TABLE note.users (
    id bigint NOT NULL,
    username text NOT NULL,
    password_hash text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY note.users ALTER COLUMN id SET (pg_attver=30968384);
ALTER TABLE ONLY note.users ALTER COLUMN username SET (pg_attver=30968384);
ALTER TABLE ONLY note.users ALTER COLUMN password_hash SET (pg_attver=30968384);
ALTER TABLE ONLY note.users ALTER COLUMN create_at SET (pg_attver=30968384);


--
-- Name: users_id_seq; Type: SEQUENCE; Schema: note; Owner: -
--

CREATE SEQUENCE note.users_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: users_id_seq; Type: SEQUENCE OWNED BY; Schema: note; Owner: -
--

ALTER SEQUENCE note.users_id_seq OWNED BY note.users.id;


--
-- Name: note_blocks id; Type: DEFAULT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.note_blocks ALTER COLUMN id SET DEFAULT nextval('note.note_blocks_id_seq'::regclass);


--
-- Name: note_folders id; Type: DEFAULT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.note_folders ALTER COLUMN id SET DEFAULT nextval('note.note_folders_id_seq'::regclass);


--
-- Name: notes id; Type: DEFAULT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.notes ALTER COLUMN id SET DEFAULT nextval('note.notes_id_seq'::regclass);


--
-- Name: users id; Type: DEFAULT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.users ALTER COLUMN id SET DEFAULT nextval('note.users_id_seq'::regclass);


--
-- Name: note_blocks note_blocks_pkey; Type: CONSTRAINT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.note_blocks
    ADD CONSTRAINT note_blocks_pkey PRIMARY KEY (id);


--
-- Name: note_folders note_folders_pkey; Type: CONSTRAINT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.note_folders
    ADD CONSTRAINT note_folders_pkey PRIMARY KEY (id);


--
-- Name: notes notes_pkey; Type: CONSTRAINT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.notes
    ADD CONSTRAINT notes_pkey PRIMARY KEY (id);


--
-- Name: sessions sessions_pkey; Type: CONSTRAINT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.sessions
    ADD CONSTRAINT sessions_pkey PRIMARY KEY (id);


--
-- Name: users users_pkey; Type: CONSTRAINT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.users
    ADD CONSTRAINT users_pkey PRIMARY KEY (id);


--
-- Name: users users_username_key; Type: CONSTRAINT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.users
    ADD CONSTRAINT users_username_key UNIQUE (username);


--
-- Name: idx_note_blocks_note_order; Type: INDEX; Schema: note; Owner: -
--

CREATE INDEX idx_note_blocks_note_order ON note.note_blocks USING btree (note_id, sort_order);


--
-- Name: idx_notes_delete_at; Type: INDEX; Schema: note; Owner: -
--

CREATE INDEX idx_notes_delete_at ON note.notes USING btree (delete_at) WHERE (delete_at IS NOT NULL);


--
-- Name: idx_notes_user_id; Type: INDEX; Schema: note; Owner: -
--

CREATE INDEX idx_notes_user_id ON note.notes USING btree (user_id);


--
-- Name: notes fk_note_folder_id; Type: FK CONSTRAINT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.notes
    ADD CONSTRAINT fk_note_folder_id FOREIGN KEY (note_folder_id) REFERENCES note.note_folders(id) ON DELETE SET NULL;


--
-- Name: notes fk_notes_user; Type: FK CONSTRAINT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.notes
    ADD CONSTRAINT fk_notes_user FOREIGN KEY (user_id) REFERENCES note.users(id) ON DELETE CASCADE;


--
-- Name: note_blocks note_blocks_note_id_fkey; Type: FK CONSTRAINT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.note_blocks
    ADD CONSTRAINT note_blocks_note_id_fkey FOREIGN KEY (note_id) REFERENCES note.notes(id) ON DELETE CASCADE;


--
-- Name: note_folders note_folders_user_id_fkey; Type: FK CONSTRAINT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.note_folders
    ADD CONSTRAINT note_folders_user_id_fkey FOREIGN KEY (user_id) REFERENCES note.users(id) ON DELETE CASCADE;


--
-- Name: sessions sessions_user_id_fkey; Type: FK CONSTRAINT; Schema: note; Owner: -
--

ALTER TABLE ONLY note.sessions
    ADD CONSTRAINT sessions_user_id_fkey FOREIGN KEY (user_id) REFERENCES note.users(id) ON DELETE CASCADE;


--
-- PostgreSQL database dump complete
--


