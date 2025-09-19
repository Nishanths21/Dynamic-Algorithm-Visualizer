#include <bits/stdc++.h>
#include <sys/wait.h> // for WEXITSTATUS

using namespace std;

static void usage() {
    cerr << "Usage: algo_runner --lang <language> --file <path-to-source>\n";
}

int main(int argc, char** argv) {
    string lang, file;
    for (int i = 1; i + 1 < argc; ++i) {
        string a = argv[i];
        if (a == "--lang") { lang = argv[++i]; }
        else if (a == "--file") { file = argv[++i]; }
        else { }
    }
    if (lang.empty() || file.empty()) { usage(); return 2; }

    string cmd;
    if (lang == "python") {
        // Use the relative path to the python runner
        cmd = string("python3 ") + "../backend/runners/python_runner.py" + " \"" + file + "\"";
    } else if (lang == "cpp") {
        string exe = "/tmp/userprog_algo_runner";
        string compile = string("g++ -std=c++17 -O2 -g -o ") + exe + " \"" + file + "\"";
        int cstat = system(compile.c_str());
        if (cstat != 0) {
            cerr << "{\"type\":\"error\",\"msg\":\"compile failed\"}\n";
            return 3;
        }
        cmd = exe;
    } else {
        cerr << "{\"type\":\"error\",\"msg\":\"language not implemented: " << lang << "\"}\n";
        return 4;
    }

    auto t0 = chrono::steady_clock::now();
    FILE* pipe = popen(cmd.c_str(), "r");
    if (!pipe) {
        cerr << "{\"type\":\"error\",\"msg\":\"failed to run command\"}\n";
        return 5;
    }

    char buf[4096];
    while (fgets(buf, sizeof(buf), pipe)) {
        fputs(buf, stdout);
        fflush(stdout);
    }

    int status = pclose(pipe);
    auto t1 = chrono::steady_clock::now();
    double ms = chrono::duration<double, std::milli>(t1 - t0).count();

    cout << "{\"type\":\"profile\",";
    cout << "\"lang\":\"" << lang << "\",";
    cout << "\"file\":\"" << file << "\",";
    cout << "\"total_time_ms\": " << static_cast<long long>(ms) << ",";
    cout << "\"exit_code\": " << (status == -1 ? -1 : WEXITSTATUS(status)) << "}" << endl;

    return 0;
}