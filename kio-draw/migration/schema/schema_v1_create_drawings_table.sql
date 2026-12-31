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
-- Name: drawings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.drawings (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    title text DEFAULT 'Untitled'::text NOT NULL,
    canvas_data text DEFAULT ''::text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL,
    update_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY public.drawings ALTER COLUMN id SET (pg_attver=35468312);
ALTER TABLE ONLY public.drawings ALTER COLUMN user_id SET (pg_attver=35468312);
ALTER TABLE ONLY public.drawings ALTER COLUMN title SET (pg_attver=35468312);
ALTER TABLE ONLY public.drawings ALTER COLUMN canvas_data SET (pg_attver=35468312);
ALTER TABLE ONLY public.drawings ALTER COLUMN create_at SET (pg_attver=35468312);
ALTER TABLE ONLY public.drawings ALTER COLUMN update_at SET (pg_attver=35468312);


--
-- Name: drawings_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.drawings_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: drawings_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.drawings_id_seq OWNED BY public.drawings.id;


--
-- Name: drawings id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.drawings ALTER COLUMN id SET DEFAULT nextval('public.drawings_id_seq'::regclass);


--
-- Name: drawings drawings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.drawings
    ADD CONSTRAINT drawings_pkey PRIMARY KEY (id);


--
-- Name: idx_drawings_user_updated; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_drawings_user_updated ON public.drawings USING btree (user_id, update_at DESC);


--
-- PostgreSQL database dump complete
--


